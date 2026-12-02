package com.example.ai

import android.util.Log
import com.example.data.models.PrescriptionItem
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class ClinicalAiSuggestion(
    val subjective: String,
    val objective: String,
    val assessmentDiagnosis: String,
    val icd10Code: String,
    val recommendedInvestigations: List<String>,
    val suggestedPrescription: List<PrescriptionItem>,
    val followUpAdvice: String,
    val clinicalAlerts: List<String> = emptyList(),
    val isCloudGemini: Boolean = false
)

object ClinicalAIEngine {

    private const val TAG = "ClinicalAIEngine"

    private val clinicalSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "subjective" to Schema.string(description = "Chief complaints and duration in medical prose"),
                "objective" to Schema.string(description = "Objective physical/clinical exam findings"),
                "assessmentDiagnosis" to Schema.string(description = "Primary clinical working diagnosis"),
                "icd10Code" to Schema.string(description = "Matching WHO ICD-10 code e.g. J06.9, K04.0, E11.9"),
                "recommendedInvestigations" to Schema.array(
                    items = Schema.string(),
                    description = "Diagnostic lab tests or imaging recommended"
                ),
                "suggestedPrescription" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "medicineName" to Schema.string(description = "Medicine brand + strength"),
                            "genericName" to Schema.string(description = "Generic pharmacological composition"),
                            "dosage" to Schema.string(description = "Single dose quantity e.g. 1 Tablet, 10 ml"),
                            "frequency" to Schema.string(description = "Schedule e.g. 1-0-1 (Twice Daily)"),
                            "timing" to Schema.string(description = "Meal relation e.g. After Food, Empty Stomach"),
                            "duration" to Schema.string(description = "Course duration e.g. 5 Days"),
                            "instructions" to Schema.string(description = "Concise patient instruction")
                        ),
                        optionalProperties = listOf("genericName", "instructions")
                    ),
                    description = "Draft prescription medications for clinician review"
                ),
                "followUpAdvice" to Schema.string(description = "Lifestyle advice and follow-up review window")
            ),
            optionalProperties = listOf("recommendedInvestigations")
        )
    }

    private val clinicalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = clinicalSchema
            }
        )
    }

    /**
     * Live Cloud Gemini (Firebase AI Logic) clinical dictation parser.
     * Supports English, Hindi, and Hinglish transcripts, respecting documented patient allergies
     * and clinic specialty context. Never falls back silently inside this method; returns Result<T>.
     */
    suspend fun analyzeClinicalDictationWithGemini(
        transcript: String,
        patientKnownAllergies: List<String> = emptyList(),
        patientChronicConditions: List<String> = emptyList(),
        clinicSpecialty: String = "General Medicine"
    ): Result<ClinicalAiSuggestion> {
        if (transcript.isBlank()) {
            return Result.failure(IllegalArgumentException("Clinical note cannot be blank."))
        }
        return try {
            val prompt = buildString {
                appendLine("You are an Indian outpatient clinical documentation assistant helping a licensed doctor.")
                appendLine("Convert the doctor's English/Hindi/Hinglish dictation into structured medical SOAP fields and draft Rx.")
                appendLine("Clinic Specialty Context: $clinicSpecialty")
                if (patientKnownAllergies.isNotEmpty()) {
                    appendLine("PATIENT KNOWN ALLERGIES (STRICTLY AVOID prescribing or related drug classes): ${patientKnownAllergies.joinToString(", ")}")
                }
                if (patientChronicConditions.isNotEmpty()) {
                    appendLine("Patient Chronic Conditions: ${patientChronicConditions.joinToString(", ")}")
                }
                appendLine()
                appendLine("Doctor Dictation:")
                appendLine(transcript.trim())
            }

            val response = withTimeout(45_000L) {
                clinicalModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            val json = JSONObject(rawJson)

            val subjective = json.optString("subjective").ifBlank { transcript.trim() }
            val objective = json.optString("objective").ifBlank { "Clinical examination findings as recorded by physician." }
            val diagnosis = json.optString("assessmentDiagnosis").ifBlank { "Clinical Evaluation" }
            val icd10 = json.optString("icd10Code").ifBlank { "R69" }
            val followUpAdvice = json.optString("followUpAdvice").ifBlank { "Review as advised by consulting physician." }

            val invArray = json.optJSONArray("recommendedInvestigations") ?: JSONArray()
            val investigations = (0 until invArray.length()).mapNotNull {
                invArray.optString(it).takeIf { s -> s.isNotBlank() }
            }

            val rxArray = json.optJSONArray("suggestedPrescription") ?: JSONArray()
            val medications = (0 until rxArray.length()).mapNotNull { idx ->
                val item = rxArray.optJSONObject(idx) ?: return@mapNotNull null
                val medName = item.optString("medicineName").trim()
                if (medName.isBlank()) return@mapNotNull null
                PrescriptionItem(
                    medicineName = medName,
                    genericName = item.optString("genericName", ""),
                    dosage = item.optString("dosage", "1 Tablet").ifBlank { "1 Tablet" },
                    frequency = item.optString("frequency", "1-0-1").ifBlank { "1-0-1" },
                    timing = item.optString("timing", "After Food").ifBlank { "After Food" },
                    duration = item.optString("duration", "5 Days").ifBlank { "5 Days" },
                    instructions = item.optString("instructions", "Take as directed")
                )
            }

            val alerts = checkAllergyAlerts(patientKnownAllergies, medications)
            Result.success(
                ClinicalAiSuggestion(
                    subjective = subjective,
                    objective = objective,
                    assessmentDiagnosis = diagnosis,
                    icd10Code = icd10,
                    recommendedInvestigations = investigations,
                    suggestedPrescription = medications,
                    followUpAdvice = followUpAdvice,
                    clinicalAlerts = alerts,
                    isCloudGemini = true
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini clinical structuring timed out", e)
            Result.failure(IllegalStateException("Gemini AI request timed out. Please retry or use offline parser."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini clinical structuring failed", e)
            Result.failure(e)
        }
    }

    /**
     * Offline / deterministic rule-based SOAP & prescription parser.
     * Supports English, Hindi, and Hinglish notes without network dependency.
     */
    fun processClinicalDictation(
        transcript: String,
        patientKnownAllergies: List<String> = emptyList(),
        patientChronicConditions: List<String> = emptyList()
    ): ClinicalAiSuggestion {
        val lower = transcript.lowercase()

        val isFever = lower.contains("fever") || lower.contains("bukhar") || lower.contains("temperature") || lower.contains("chills")
        val isCoughCold = lower.contains("cough") || lower.contains("khansi") || lower.contains("cold") || lower.contains("throat") || lower.contains("gala")
        val isToothPain = lower.contains("tooth") || lower.contains("dant") || lower.contains("molar") || lower.contains("cavity") || lower.contains("dental") || lower.contains("gums")
        val isSkinRash = lower.contains("rash") || lower.contains("itching") || lower.contains("khujli") || lower.contains("allergy") || lower.contains("skin")
        val isJointPain = lower.contains("joint") || lower.contains("knee") || lower.contains("ghutne") || lower.contains("back pain") || lower.contains("dard")
        val isStomachPain = lower.contains("stomach") || lower.contains("pet") || lower.contains("acidity") || lower.contains("vomit") || lower.contains("diarrhea") || lower.contains("loose motion")

        val subjective: String
        val objective: String
        val diagnosis: String
        val icd10: String
        val investigations: MutableList<String> = mutableListOf()
        val medications: MutableList<PrescriptionItem> = mutableListOf()
        val followUp: String

        when {
            isToothPain -> {
                subjective = "Patient complains of severe throbbing dental pain aggravated by cold fluids and chewing."
                objective = "Intraoral Exam: Deep occlusal cavitation with tenderness on vertical percussion."
                diagnosis = "Acute Irreversible Pulpitis with Symptomatic Apical Periodontitis"
                icd10 = "K04.0"
                investigations.addAll(listOf("Digital IOPA X-Ray", "Vitality Pulp Testing"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Amoxicillin + Potassium Clavulanate (Augmentin 625mg)",
                        genericName = "Amoxicillin 500mg + Clavulanic Acid 125mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-1 (Twice Daily)",
                        timing = "After Food",
                        duration = "5 Days",
                        instructions = "Complete full 5-day antibiotic course"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Zerodol-SP Tablet",
                        genericName = "Aceclofenac 100mg + Paracetamol 325mg + Serratiopeptidase 15mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-1 (Twice Daily)",
                        timing = "After Food",
                        duration = "3 Days",
                        instructions = "Take for pain relief as needed"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Pan 40 Tablet",
                        genericName = "Pantoprazole 40mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-0 (Morning)",
                        timing = "Empty Stomach",
                        duration = "5 Days",
                        instructions = "Gastric protection"
                    )
                )
                followUp = "Return for Root Canal Therapy (RCT) / dental procedure review within 48 hours."
            }

            isFever && isCoughCold -> {
                subjective = "Patient presents with acute onset fever, sore throat, and dry persistent cough."
                objective = "Pharynx: Congested posterior pharyngeal wall. Chest: Bilateral vesicular breath sounds, clear."
                diagnosis = "Acute Upper Respiratory Tract Infection (Viral Pharyngitis)"
                icd10 = "J06.9"
                investigations.addAll(listOf("Complete Blood Count (CBC) with ESR", "Rapid Antigen Test (if high fever persists)"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Dolo 650mg Tablet",
                        genericName = "Paracetamol 650mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-1 (Or SOS if temp > 99.5°F, max 4/day)",
                        timing = "After Food",
                        duration = "3 Days",
                        instructions = "Keep 6-hour gap between doses"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Montek-LC Tablet",
                        genericName = "Montelukast 10mg + Levocetirizine 5mg",
                        dosage = "1 Tablet",
                        frequency = "0-0-1 (At Bedtime)",
                        timing = "After Food",
                        duration = "5 Days",
                        instructions = "Take at night"
                    )
                )
                followUp = "Review after 3 days. Seek immediate care if high fever or breathlessness occurs."
            }

            isSkinRash -> {
                subjective = "Patient reports itchy erythematous rash. Known allergies: ${patientKnownAllergies.joinToString(", ").ifEmpty { "None documented" }}."
                objective = "Dermatological Exam: Multiple well-demarcated urticarial wheals. No mucosal involvement."
                diagnosis = "Acute Urticaria / Allergic Contact Dermatitis"
                icd10 = "L50.0"
                investigations.addAll(listOf("Serum IgE Level", "CBC with Absolute Eosinophil Count"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Allegra 120mg Tablet",
                        genericName = "Fexofenadine Hydrochloride 120mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-0 (Morning)",
                        timing = "Before Food",
                        duration = "5 Days",
                        instructions = "Non-sedating antihistamine"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Calamine Lotion 100ml",
                        genericName = "Calamine + Zinc Oxide",
                        dosage = "Apply gently",
                        frequency = "Twice daily",
                        timing = "External application",
                        duration = "5 Days",
                        instructions = "Apply locally over itchy spots"
                    )
                )
                followUp = "Review in 5 days. Avoid suspected trigger soaps or fabrics."
            }

            isStomachPain -> {
                subjective = "Patient complains of burning epigastric discomfort, sour belching, and acidity."
                objective = "Abdomen: Soft, mild epigastric tenderness on palpation. Normal bowel sounds."
                diagnosis = "Gastroesophageal Reflux Disease (GERD) with Acute Gastritis"
                icd10 = "K21.9"
                investigations.addAll(listOf("Ultrasound Abdomen (if persistent)", "Stool Routine"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Pan-D Capsule",
                        genericName = "Pantoprazole 40mg + Domperidone 30mg",
                        dosage = "1 Capsule",
                        frequency = "1-0-0 (Morning)",
                        timing = "Empty Stomach (30 mins before breakfast)",
                        duration = "7 Days",
                        instructions = "Swallow whole with water"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Gelusil MPS Liquid",
                        genericName = "Aluminium Hydroxide + Magnesium Hydroxide + Simethicone",
                        dosage = "10 ml",
                        frequency = "After meals & bedtime",
                        timing = "After Meals",
                        duration = "5 Days",
                        instructions = "Shake bottle well before use"
                    )
                )
                followUp = "Review in 7 days. Small frequent meals, avoid spicy/oily food."
            }

            isJointPain -> {
                subjective = "Patient reports persistent knee/back joint pain aggravated by stairs and sitting cross-legged."
                objective = "Musculoskeletal: Joint line tenderness (+ve), mild crepitus on flexion."
                diagnosis = "Osteoarthritis / Mechanical Joint Pain"
                icd10 = "M17.9"
                investigations.addAll(listOf("Digital X-Ray Affected Joint AP/Lateral", "Serum Uric Acid"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Zerodol-P Tablet",
                        genericName = "Aceclofenac 100mg + Paracetamol 325mg",
                        dosage = "1 Tablet",
                        frequency = "1-0-1 (Twice Daily)",
                        timing = "After Food",
                        duration = "5 Days",
                        instructions = "Take after food with water"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Volini Pain Relief Gel",
                        genericName = "Diclofenac Diethylamine Gel",
                        dosage = "Gentle local application",
                        frequency = "2-3 times daily",
                        timing = "External application",
                        duration = "7 Days",
                        instructions = "Apply gently over affected joint"
                    )
                )
                followUp = "Review after 5 days with X-rays."
            }

            lower.contains("pregnant") || lower.contains("antenatal") || lower.contains("garbh") || lower.contains("lmp") -> {
                subjective = "Antenatal patient presents for routine obstetric check-up."
                objective = "Vitals stable; obstetric abdominal exam consistent with gestational age."
                diagnosis = "Supervision of Normal Pregnancy"
                icd10 = "O80"
                investigations.addAll(listOf("75g Oral Glucose Tolerance Test (DIPSI)", "Hemoglobin & Urine Routine"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Autrin Capsule",
                        genericName = "Ferrous Fumarate + Folic Acid 500mcg",
                        dosage = "1 Capsule",
                        frequency = "1-0-0 (Morning)",
                        timing = "After Breakfast",
                        duration = "30 Days",
                        instructions = "Avoid tea or calcium for 2 hours"
                    )
                )
                medications.add(
                    PrescriptionItem(
                        medicineName = "Shelcal 500 Tablet",
                        genericName = "Calcium Carbonate 500mg + Vitamin D3 250 IU",
                        dosage = "1 Tablet",
                        frequency = "0-0-1 (Night)",
                        timing = "After Dinner",
                        duration = "30 Days",
                        instructions = "Take after night meal"
                    )
                )
                followUp = "Routine antenatal review in 4 weeks."
            }

            else -> {
                val chronicHint = if (patientChronicConditions.isNotEmpty()) {
                    " History of: ${patientChronicConditions.joinToString(", ")}."
                } else ""
                subjective = "Patient presents with symptoms: $transcript.$chronicHint"
                objective = "General examination: Conscious, oriented, vitals stable."
                diagnosis = "Symptomatic Clinical Evaluation"
                icd10 = "R68.89"
                investigations.addAll(listOf("Routine Blood Examination (CBC, ESR)"))
                medications.add(
                    PrescriptionItem(
                        medicineName = "Multivitamin & Zinc (Becozym C Forte)",
                        genericName = "B-Complex + Vitamin C + Zinc",
                        dosage = "1 Tablet",
                        frequency = "1-0-0 (Morning)",
                        timing = "After Food",
                        duration = "10 Days",
                        instructions = "Nutritional support"
                    )
                )
                followUp = "Follow up in 3 to 5 days."
            }
        }

        val alerts = checkAllergyAlerts(patientKnownAllergies, medications)
        return ClinicalAiSuggestion(
            subjective = subjective,
            objective = objective,
            assessmentDiagnosis = diagnosis,
            icd10Code = icd10,
            recommendedInvestigations = investigations,
            suggestedPrescription = medications,
            followUpAdvice = followUp,
            clinicalAlerts = alerts,
            isCloudGemini = false
        )
    }

    private fun checkAllergyAlerts(
        patientKnownAllergies: List<String>,
        medications: List<PrescriptionItem>
    ): List<String> {
        val alerts = mutableListOf<String>()
        patientKnownAllergies.forEach { allergy ->
            val allergyLower = allergy.lowercase()
            if (allergyLower.contains("penicillin") || allergyLower.contains("amoxicillin")) {
                val hasPenicillinMed = medications.any {
                    it.medicineName.lowercase().contains("amoxicillin") ||
                        it.medicineName.lowercase().contains("augmentin") ||
                        it.genericName.lowercase().contains("amoxicillin")
                }
                if (hasPenicillinMed) {
                    alerts.add("CRITICAL DRUG ALLERGY WARNING: Patient has a documented allergy to '$allergy'. Augmentin / Amoxicillin is CONTRAINDICATED! Replace with Azithromycin or Clindamycin.")
                }
            }
            if (allergyLower.contains("aspirin") || allergyLower.contains("nsaid")) {
                val hasNsaidMed = medications.any {
                    it.medicineName.lowercase().contains("aceclofenac") ||
                        it.medicineName.lowercase().contains("diclofenac") ||
                        it.medicineName.lowercase().contains("zerodol") ||
                        it.medicineName.lowercase().contains("ibuprofen")
                }
                if (hasNsaidMed) {
                    alerts.add("DRUG ALLERGY WARNING: Patient has documented NSAID/Aspirin hypersensitivity.")
                }
            }
            if (allergyLower.contains("sulfa") && medications.any { it.medicineName.lowercase().contains("sulfa") }) {
                alerts.add("DRUG ALLERGY WARNING: Patient has a documented allergy to Sulfonamides.")
            }
        }
        return alerts
    }

    /**
     * Generates patient-friendly educational health tips for the clinic communications module.
     */
    fun generateHealthTip(specialty: String, language: String = "en"): String {
        return when (specialty.lowercase()) {
            "dental" -> if (language == "hi") {
                "स्वस्थ दांतों के लिए दिन में दो बार ब्रश करें और हर 6 महीने में डेंटल चेकअप जरूर करवाएं। खाने के बाद कुल्ला करना न भूलें।"
            } else {
                "Dental Care Tip: Brushing twice daily and flossing between teeth prevents up to 80% of gum disease and cavities. Schedule preventive dental scaling every 6 months."
            }
            "pediatrics" -> if (language == "hi") {
                "बच्चों के टीकाकरण में देरी न करें। समय पर वैक्सीन लगवाने से बच्चा कई गंभीर बीमारियों से सुरक्षित रहता है।"
            } else {
                "Child Care Tip: Keep your child's immunization schedule on track to build lasting immunity against preventable infections."
            }
            else -> if (language == "hi") {
                "रोजाना कम से कम 30 मिनट की सैर और पर्याप्त पानी पीना आपके दिल और मेटाबॉलिज्म को स्वस्थ रखता है। बीपी और शुगर की नियमित जांच कराएं।"
            } else {
                "Heart & Wellness Tip: 30 minutes of brisk walking daily and reducing dietary salt helps maintain healthy blood pressure and metabolic fitness."
            }
        }
    }
}

