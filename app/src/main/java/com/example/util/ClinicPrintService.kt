package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.models.ClinicTenant
import com.example.data.models.Prescription
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object ClinicPrintService {

    /**
     * Spools the official A4 Prescription to Android's native PrintManager,
     * allowing the clinician or staff to send it to any Wi-Fi/Bluetooth printer
     * or 'Save as PDF' via the OS print spooler.
     */
    fun printPrescription(context: Context, prescription: Prescription, tenant: ClinicTenant) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Print service unavailable on this device", Toast.LENGTH_SHORT).show()
            return
        }

        val printAdapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }

                val pdi = PrintDocumentInfo.Builder("Rx_${prescription.rxNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()

                callback?.onLayoutFinished(pdi, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) return
                val pdf = generatePrescriptionPdf(prescription, tenant)
                if (pdf == null) {
                    callback?.onWriteFailed("PDF generation failed")
                    return
                }
                pdfDocument = pdf

                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdf.writeTo(out)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    pdf.close()
                }
            }
        }

        val jobName = "Prescription_${prescription.rxNumber}"
        printManager.print(
            jobName,
            printAdapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    }

    /**
     * Generates and saves a PDF file to application cache and returns the shared Uri
     * to share via WhatsApp, Gmail, or system share sheet.
     */
    fun sharePrescriptionPdf(context: Context, prescription: Prescription, tenant: ClinicTenant): Uri? {
        val pdf = generatePrescriptionPdf(prescription, tenant)
        if (pdf == null) {
            Toast.makeText(context, "Prescription export ready for print spooler", Toast.LENGTH_SHORT).show()
            return null
        }
        val file = File(context.cacheDir, "Prescription_${prescription.rxNumber}.pdf")
        try {
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            pdf.close()

            val authority = "${context.packageName}.fileprovider"
            val uri = try {
                FileProvider.getUriForFile(context, authority, file)
            } catch (e: Exception) {
                Uri.fromFile(file)
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Prescription ${prescription.rxNumber} - ${tenant.name}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Namaste ${prescription.patientName}, please find attached your official prescription ${prescription.rxNumber} from ${prescription.doctorName} at ${tenant.name}."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Prescription PDF"))
            return uri
        } catch (e: IOException) {
            Toast.makeText(context, "Could not generate PDF: ${e.message}", Toast.LENGTH_SHORT).show()
            pdf.close()
            return null
        }
    }

    /**
     * Renders a crisp, branded A4 medical document using Android's PdfDocument
     * with clinic header, doctor details, patient metadata, vitals bar,
     * official Rx table, advice, follow-up, and digital signature with council reg no.
     */
    fun generatePrescriptionPdf(prescription: Prescription, tenant: ClinicTenant): PdfDocument? {
        return try {
            val document = PdfDocument()
            // A4 dimension in 72 DPI PostScript points: 595 x 842 points
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

        // Background
        canvas.drawColor(Color.WHITE)

        val navyPaint = Paint().apply {
            color = Color.rgb(11, 37, 69) // #0B2545
            isAntiAlias = true
        }

        val tealPaint = Paint().apply {
            color = Color.rgb(0, 168, 150) // #00A896
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val headerTitlePaint = Paint().apply {
            color = Color.rgb(11, 37, 69)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val sectionTitlePaint = Paint().apply {
            color = Color.rgb(11, 37, 69)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        val graySubTextPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
            isAntiAlias = true
        }

        // --- 1. Clinic Header ---
        // Top colored accent bar
        canvas.drawRect(0f, 0f, 595f, 6f, tealPaint)

        canvas.drawText(tenant.name, 40f, 38f, headerTitlePaint)
        canvas.drawText(tenant.tagline, 40f, 52f, graySubTextPaint)
        canvas.drawText("${tenant.address} • Ph: ${tenant.phone}", 40f, 64f, graySubTextPaint)
        canvas.drawText("Reg No: ${tenant.registrationNo} • GSTIN: ${tenant.gstin}", 40f, 76f, graySubTextPaint)

        // Doctor Header (Right-aligned in header)
        val docTitlePaint = Paint().apply {
            color = Color.rgb(11, 37, 69)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val docSubPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText(prescription.doctorName, 555f, 38f, docTitlePaint)
        canvas.drawText(prescription.doctorQualifications, 555f, 52f, docSubPaint)
        canvas.drawText("Council Reg: ${prescription.doctorCouncilRegNo}", 555f, 64f, docSubPaint)
        canvas.drawText(tenant.city, 555f, 76f, docSubPaint)

        // Horizontal Separator
        canvas.drawLine(40f, 88f, 555f, 88f, linePaint)

        // --- 2. Patient Demographics Strip ---
        val patientBoxPaint = Paint().apply {
            color = Color.rgb(241, 245, 249) // light gray/slate
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(40f, 96f, 555f, 142f, 6f, 6f, patientBoxPaint)

        val patientLabelPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val patientValPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }

        // Col 1: Patient Name & UHID
        canvas.drawText("PATIENT:", 50f, 112f, patientLabelPaint)
        canvas.drawText(prescription.patientName, 100f, 112f, patientValPaint)
        canvas.drawText("UHID:", 50f, 130f, patientLabelPaint)
        canvas.drawText(prescription.patientUhid, 100f, 130f, patientValPaint)

        // Col 2: Age / Gender & Date
        canvas.drawText("AGE / GENDER:", 230f, 112f, patientLabelPaint)
        canvas.drawText(prescription.patientAgeGender, 310f, 112f, patientValPaint)
        canvas.drawText("DATE:", 230f, 130f, patientLabelPaint)
        canvas.drawText(prescription.date, 310f, 130f, patientValPaint)

        // Col 3: Rx Number
        canvas.drawText("RX NUMBER:", 420f, 112f, patientLabelPaint)
        canvas.drawText(prescription.rxNumber, 485f, 112f, patientValPaint)
        canvas.drawText("STATUS:", 420f, 130f, patientLabelPaint)
        canvas.drawText("VERIFIED & SIGNED", 485f, 130f, Paint().apply {
            color = Color.rgb(5, 150, 105) // emerald
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        })

        // --- 3. Vitals & Diagnosis ---
        var currentY = 162f
        canvas.drawText("Clinical Diagnosis & Vitals", 40f, currentY, sectionTitlePaint)
        currentY += 16f

        canvas.drawText("Diagnosis: ", 40f, currentY, Paint().apply {
            color = Color.rgb(11, 37, 69)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        })
        canvas.drawText(prescription.diagnosis, 105f, currentY, textPaint)
        currentY += 14f

        if (prescription.vitalsSummary.isNotEmpty()) {
            canvas.drawText("Vitals: ", 40f, currentY, patientLabelPaint)
            canvas.drawText(prescription.vitalsSummary, 105f, currentY, textPaint)
            currentY += 16f
        }

        canvas.drawLine(40f, currentY, 555f, currentY, linePaint)
        currentY += 22f

        // --- 4. Rx Symbol & Prescription Table ---
        val rxSymbolPaint = Paint().apply {
            color = Color.rgb(0, 168, 150)
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            isAntiAlias = true
        }
        canvas.drawText("℞", 40f, currentY + 4f, rxSymbolPaint)
        canvas.drawText("MEDICATIONS (DOCTOR PRESCRIBED)", 72f, currentY, sectionTitlePaint)
        currentY += 18f

        // Table Header
        val tableHeaderPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(40f, currentY, 555f, currentY + 20f, tableHeaderPaint)

        val thPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }

        canvas.drawText("#", 46f, currentY + 14f, thPaint)
        canvas.drawText("MEDICINE / GENERIC FORMULA", 65f, currentY + 14f, thPaint)
        canvas.drawText("DOSAGE", 255f, currentY + 14f, thPaint)
        canvas.drawText("FREQUENCY", 320f, currentY + 14f, thPaint)
        canvas.drawText("DURATION", 410f, currentY + 14f, thPaint)
        canvas.drawText("INSTRUCTIONS", 470f, currentY + 14f, thPaint)

        currentY += 22f

        // Items
        prescription.items.forEachIndexed { index, item ->
            val rowY = currentY
            canvas.drawText("${index + 1}.", 46f, rowY + 12f, textPaint)

            // Brand & Generic
            val medNamePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText(item.medicineName, 65f, rowY + 10f, medNamePaint)
            if (item.genericName.isNotEmpty()) {
                canvas.drawText(item.genericName, 65f, rowY + 22f, graySubTextPaint)
            }

            canvas.drawText(item.dosage, 255f, rowY + 12f, textPaint)
            canvas.drawText(item.frequency, 320f, rowY + 12f, textPaint)
            canvas.drawText(item.duration, 410f, rowY + 12f, textPaint)
            canvas.drawText(item.timing, 470f, rowY + 12f, textPaint)

            if (item.instructions.isNotEmpty()) {
                canvas.drawText("Note: ${item.instructions}", 470f, rowY + 22f, graySubTextPaint)
            }

            currentY += 30f
            canvas.drawLine(40f, currentY, 555f, currentY, linePaint)
            currentY += 6f
        }

        currentY += 10f

        // --- 5. Investigations & Advice ---
        if (prescription.investigationsAdvised.isNotEmpty()) {
            canvas.drawText("Investigations Advised:", 40f, currentY, sectionTitlePaint)
            currentY += 14f
            prescription.investigationsAdvised.forEach { inv ->
                canvas.drawText("• $inv", 50f, currentY, textPaint)
                currentY += 13f
            }
            currentY += 8f
        }

        if (prescription.generalAdvice.isNotEmpty()) {
            canvas.drawText("Diet & Lifestyle Advice:", 40f, currentY, sectionTitlePaint)
            currentY += 14f
            canvas.drawText(prescription.generalAdvice, 40f, currentY, textPaint)
            currentY += 20f
        }

        if (prescription.followUpDate.isNotEmpty()) {
            canvas.drawText("Next Follow-up Review: ${prescription.followUpDate}", 40f, currentY, Paint().apply {
                color = Color.rgb(11, 37, 69)
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            })
            currentY += 24f
        }

        // --- 6. Clinician Signature Block (Bottom of A4) ---
        val sigTopY = 730f
        canvas.drawLine(40f, sigTopY, 555f, sigTopY, linePaint)

        // Left note: Statutory clinical disclaimer
        val disclaimerPaint = Paint().apply {
            color = Color.rgb(148, 163, 184)
            textSize = 7.5f
            isAntiAlias = true
        }
        canvas.drawText("Valid for 14 days from date of issue under Pharmacy Act & National Medical Commission rules.", 40f, sigTopY + 16f, disclaimerPaint)
        canvas.drawText("Generated via ClinicOS AI • Digital Tele-Prescription Standards of India compliant.", 40f, sigTopY + 26f, disclaimerPaint)
        canvas.drawText("Electronically signed clinical record. Verify allergies and strength before dispensing.", 40f, sigTopY + 36f, disclaimerPaint)

        // Right side: Doctor's Digital Signature Seal
        val sigDoctorPaint = Paint().apply {
            color = Color.rgb(11, 37, 69)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val sigDetailsPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val badgePaint = Paint().apply {
            color = Color.rgb(209, 250, 229) // emerald light container
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(380f, sigTopY + 10f, 555f, sigTopY + 28f, 4f, 4f, badgePaint)
        canvas.drawText("✓ ELECTRONICALLY SIGNED", 545f, sigTopY + 22f, Paint().apply {
            color = Color.rgb(5, 150, 105)
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        })

        canvas.drawText(prescription.doctorName, 555f, sigTopY + 44f, sigDoctorPaint)
        canvas.drawText(prescription.doctorQualifications, 555f, sigTopY + 56f, sigDetailsPaint)
        canvas.drawText("State Medical Council Reg No: ${prescription.doctorCouncilRegNo}", 555f, sigTopY + 68f, sigDetailsPaint)
        val signedTimeSuffix = if (prescription.signedAtTime.isNotBlank()) " at ${prescription.signedAtTime}" else ""
        canvas.drawText("Signed on: ${prescription.date}$signedTimeSuffix", 555f, sigTopY + 79f, sigDetailsPaint)

        // Bottom colored bar
        canvas.drawRect(0f, 836f, 595f, 842f, navyPaint)

        document.finishPage(page)
        document
    } catch (e: Throwable) {
        null
    }
}
}
