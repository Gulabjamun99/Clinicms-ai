package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.*
import com.example.data.local.entities.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        PatientEntity::class,
        AppointmentEntity::class,
        PrescriptionEntity::class,
        InvoiceEntity::class,
        DentalToothEntity::class,
        InventoryMedicineEntity::class,
        DiseaseEntity::class,
        WhatsAppLogEntity::class,
        AuditLogEntity::class,
        PaymentRecordEntity::class,
        CommunicationJobEntity::class,
        FollowUpTaskEntity::class,
        ClinicTenantEntity::class,
        ClinicDoctorEntity::class,
        LabReportEntity::class,
        WhatsAppRequestEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ClinicDatabase : RoomDatabase() {

    abstract fun patientDao(): PatientDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun prescriptionDao(): PrescriptionDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun dentalDao(): DentalDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun diseaseDao(): DiseaseDao
    abstract fun whatsAppDao(): WhatsAppDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun paymentRecordDao(): PaymentRecordDao
    abstract fun communicationJobDao(): CommunicationJobDao
    abstract fun followUpTaskDao(): FollowUpTaskDao
    abstract fun clinicTenantDao(): ClinicTenantDao
    abstract fun clinicDoctorDao(): ClinicDoctorDao
    abstract fun labReportDao(): LabReportDao
    abstract fun whatsAppRequestDao(): WhatsAppRequestDao

    companion object {
        @Volatile
        private var INSTANCE: ClinicDatabase? = null

        fun getDatabase(context: Context): ClinicDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ClinicDatabase::class.java,
                    "clinicos_database.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
