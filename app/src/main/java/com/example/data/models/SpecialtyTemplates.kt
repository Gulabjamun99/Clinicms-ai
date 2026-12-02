package com.example.data.models

object SpecialtyTemplates {

    val allTemplates: List<SpecialtyTemplate> = listOf(
        SpecialtyTemplate(
            id = "tpl_general",
            name = "General Medicine / Internal Medicine",
            specialty = "General Medicine",
            iconName = "LocalHospital",
            chiefComplaintsDefault = "Acute fever, cough, body ache, fatigue",
            hpiDefault = "Onset 3 days ago, intermittent fever relieved by antipyretics, dry cough, sore throat. No chest pain, no breathlessness.",
            examGuide = "General: Conscious, oriented, febrile (100.2°F), no pallor, no icterus, no clubbing.\nRespiratory: Vesicular breath sounds bilaterally, no rhonchi or crackles.\nCardiovascular: S1, S2 heard, no murmurs.\nAbdomen: Soft, non-tender, normal bowel sounds.",
            customSections = listOf(
                TemplateSection(
                    title = "Review of Systems (ROS)",
                    defaultPrompt = "CVS: Normal | RS: Clear | GI: Mild nausea | CNS: Intact",
                    helperNotes = "Cardiovascular, Respiratory, Gastrointestinal, Neurological"
                ),
                TemplateSection(
                    title = "Chronic Disease Surveillance",
                    defaultPrompt = "Check Blood Pressure, Fasting Glucose, Lipid profile compliance",
                    helperNotes = "Hypertension, T2DM, Thyroid monitoring"
                )
            ),
            defaultInvestigations = listOf(
                "Complete Blood Count (CBC) with ESR",
                "Urine Routine & Microscopy",
                "Serum Dengue NS1 / Widal (if fever > 3 days)"
            ),
            defaultAdvice = "Adequate hydration (2.5 - 3L warm fluids/day), light home-cooked meals, steam inhalation, rest."
        ),

        SpecialtyTemplate(
            id = "tpl_dental",
            name = "Dental Surgery & Odontogram",
            specialty = "Dental Surgery",
            iconName = "MedicalServices",
            chiefComplaintsDefault = "Severe toothache in right lower back tooth on chewing and cold exposure",
            hpiDefault = "Throbbing pain in tooth #46 since 4 days. Radiates to right ear. Disturbs sleep at night.",
            examGuide = "Intraoral Exam:\n- Tooth #46: Deep disto-occlusal cavitation with pulpal exposure, tender to vertical percussion (+ve).\n- Gingiva: Marginal gingivitis localized to lower right quadrant, probing depth 3mm.\n- Occlusion: Class I Molar relationship.\n- Soft Tissues: Buccal mucosa, tongue, and floor of mouth healthy. No vestibular swelling.",
            customSections = listOf(
                TemplateSection(
                    title = "Odontogram Mapping (FDI 11-48)",
                    defaultPrompt = "Tooth 46: Caries into pulp (RCT + Crown planned). Tooth 26: Intact restoration.",
                    helperNotes = "Interactive 32-tooth FDI grid integrated"
                ),
                TemplateSection(
                    title = "Periodontal Screening (Gingival Index)",
                    defaultPrompt = "Plaque Score: Moderate | Calculus: Supragingival Grade 1 | Bleeding on Probing: Mild",
                    helperNotes = "CPITN / Periodontal probing depth"
                )
            ),
            defaultInvestigations = listOf(
                "Digital Intraoral Periapical (IOPA) Radiograph #46",
                "Cold Thermal Pulp Vitality Test #46",
                "Orthopantomogram (OPG - Full Mouth X-Ray)"
            ),
            defaultAdvice = "Avoid chewing hard or sticky foods on affected side. Warm saline mouth rinses 3-4 times daily. Maintain gentle brushing."
        ),

        SpecialtyTemplate(
            id = "tpl_pediatrics",
            name = "Pediatrics & Child Health",
            specialty = "Pediatrics",
            iconName = "ChildCare",
            chiefComplaintsDefault = "High fever for 2 days, runny nose, reduced oral intake in 6-year-old child",
            hpiDefault = "Fever recorded up to 101.4°F at home. Child active between fever spikes. Mild dry cough. No vomiting, no convulsions.",
            examGuide = "Vitals: Heart rate 104 bpm, Resp rate 24/min, Temp 100.8°F, Wt 20.5 kg (50th percentile WHO).\nGeneral: Alert, responsive, well-hydrated, no cyanosis, no grunting.\nENT: Mildly hyperemic tonsils, clear bilateral tympanic membranes.\nChest: Clear breath sounds bilaterally.",
            customSections = listOf(
                TemplateSection(
                    title = "Developmental Milestones & Growth",
                    defaultPrompt = "Weight: 20.5 kg (50th centile) | Height: 114 cm (50th centile) | Milestones appropriate for 6 years",
                    helperNotes = "Motor, language, social milestones per IAP guidelines"
                ),
                TemplateSection(
                    title = "Immunization Status (IAP National Schedule)",
                    defaultPrompt = "Vaccinations up-to-date till 5 years (MMR, DTP booster given). Annual Influenza vaccine due.",
                    helperNotes = "Check BCG, Pentavalent, OPV, IPV, Rotavirus, MR, Typhoid, Hepatitis"
                )
            ),
            defaultInvestigations = listOf(
                "Complete Blood Count (CBC) with Peripheral Smear",
                "Urine Routine Examination"
            ),
            defaultAdvice = "Offer frequent small sips of oral fluids, coconut water, fresh fruit puree. Sponge with lukewarm water if temp > 101°F. Do not give Aspirin."
        ),

        SpecialtyTemplate(
            id = "tpl_dermatology",
            name = "Dermatology & Skin",
            specialty = "Dermatology",
            iconName = "Face",
            chiefComplaintsDefault = "Intensely itchy reddish rash on both forearms and neck for 3 days",
            hpiDefault = "Started as small red bumps, progressively enlarged with persistent pruritus. Worsens at night and with sweat. History of using a new topical lotion 5 days ago.",
            examGuide = "Dermatological Examination:\n- Lesion Morphology: Multiple discrete to confluent erythematous papules and urticarial wheals with excoriation marks.\n- Distribution: Bilateral flexor aspect of forearms, anterior neck.\n- Fitzpatrick Skin Type: Type IV.\n- Mucosa / Nails: Uninvolved. No targetoid lesions. Nikolsky sign negative.",
            customSections = listOf(
                TemplateSection(
                    title = "Lesion Characteristics & Fitzpatrick Phototype",
                    defaultPrompt = "Fitzpatrick Type IV | Morphology: Papular urticaria with superficial scratch marks",
                    helperNotes = "Macule, Papule, Plaque, Pustule, Wheal, Vesicle, Scale"
                ),
                TemplateSection(
                    title = "Trigger & Topical Exposure History",
                    defaultPrompt = "New synthetic lotion exposure | No drug ingestion history | No pet contact",
                    helperNotes = "Soaps, cosmetics, chemicals, occupational contactants"
                )
            ),
            defaultInvestigations = listOf(
                "Serum Absolute Eosinophil Count (AEC)",
                "Serum Total IgE",
                "Skin Patch Testing (if recurrent contact allergy suspected)"
            ),
            defaultAdvice = "Avoid hot showers; use lukewarm water and syndet cleansing bars. Pat skin dry gently. Apply soothing calamine lotion. Keep fingernails short."
        ),

        SpecialtyTemplate(
            id = "tpl_gynae",
            name = "Obstetrics & Gynecology (OB-GYN)",
            specialty = "Gynecology & Obstetrics",
            iconName = "PregnantWoman",
            chiefComplaintsDefault = "Routine second trimester antenatal consultation (24 weeks gestation)",
            hpiDefault = "LMP: 12/03/2026. EDD: 19/12/2026. Gestational age: 24 weeks + 2 days. Primigravida (G1 P0 L0 A0). Good fetal movements felt daily. No bleeding or fluid leakage per vaginam.",
            examGuide = "Vitals: BP 110/72 mmHg, Weight 62 kg (weight gain 6kg since conception), No pedal edema.\nPer Abdomen: Uterus 24 weeks size, relaxed. Fundal height corresponds to gestational age.\nFetal Heart Rate (FHR): 144 bpm, regular (Doppler confirmed).",
            customSections = listOf(
                TemplateSection(
                    title = "Obstetric Formula & Gestational Timings",
                    defaultPrompt = "LMP: 12/03/2026 | EDD: 19/12/2026 (Naegele's rule) | Score: G1 P0 L0 A0",
                    helperNotes = "Gravida, Para, Living children, Abortions"
                ),
                TemplateSection(
                    title = "Antenatal Lab & Scan Review",
                    defaultPrompt = "Anomaly Ultrasound (19 weeks): Single live intrauterine fetus, normal anatomy, placenta posterior upper segment.",
                    helperNotes = "Triple/Quadruple marker, Anomaly Scan, OGTT screening"
                )
            ),
            defaultInvestigations = listOf(
                "Repeat Hemoglobin & Blood Group Confirmation",
                "75g Oral Glucose Tolerance Test (DIPSI OGTT)",
                "Routine Urine for Albumin and Sugar",
                "Obstetric Growth & Doppler Scan at 28-32 weeks"
            ),
            defaultAdvice = "Continue daily Iron + Folic Acid (60mg Fe + 500mcg FA) and Calcium 500mg BD. Sleep in left lateral position. Maintain daily fetal movement chart (DFMC)."
        ),

        SpecialtyTemplate(
            id = "tpl_orthopedics",
            name = "Orthopedics & Joint Care",
            specialty = "Orthopedics",
            iconName = "Accessible",
            chiefComplaintsDefault = "Bilateral knee pain and stiffness on climbing stairs and rising from sitting",
            hpiDefault = "Pain started 6 months ago, progressively worsening. Left knee more severe than right. Morning stiffness lasts 15-20 minutes. No history of direct trauma.",
            examGuide = "Inspection: No obvious varus/valgus deformity, mild fullness over suprapatellar pouch bilaterally.\nPalpation: Medial joint line tenderness present on left knee. Mild local warmth, no erythema.\nRange of Motion (ROM): Flexion 0° to 120° with coarse patellofemoral crepitus.\nLigament Stability: Anterior/Posterior Drawer negative, Lachman negative, Medial/Lateral collateral ligaments intact.",
            customSections = listOf(
                TemplateSection(
                    title = "Joint Examination & Range of Motion (ROM)",
                    defaultPrompt = "Active ROM: 0° - 120° | Crepitus: Coarse patellofemoral | Medial joint line tenderness (+)",
                    helperNotes = "Flexion, Extension, Internal/External rotation degrees"
                ),
                TemplateSection(
                    title = "Gait Analysis & Weight-bearing Assessment",
                    defaultPrompt = "Antalgic gait favor left lower limb | Able to bear full weight with mild hesitation",
                    helperNotes = "Gait pattern, assistive device, foot alignment"
                )
            ),
            defaultInvestigations = listOf(
                "Digital X-Ray Both Knees (Standing Anteroposterior & Lateral Views)",
                "Serum Uric Acid & Serum Calcium",
                "Serum ESR & C-Reactive Protein (CRP)"
            ),
            defaultAdvice = "Quadriceps isometric strengthening exercises, avoid cross-legged sitting on floor, avoid Indian-style squatting toilets, maintain healthy body weight."
        )
    )

    fun getTemplateById(id: String): SpecialtyTemplate {
        return allTemplates.find { it.id == id } ?: allTemplates.first()
    }
}
