package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "students",
    indices = [
        Index(value = ["className", "section"]),
        Index(value = ["fullName"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val className: String,
    val section: String = "",
    val rollNumber: String,
    val gender: String = "ছাত্র",
    val guardianName: String,
    val guardianPhone: String,
    val address: String = "",
    val dateOfBirth: String = "",
    val bloodGroup: String = "",
    val monthlyFee: Double = 500.0,
    val admissionDate: String = "",
    val photoUri: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId", "date"], unique = true),
        Index(value = ["date"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val date: String, // yyyy-MM-dd
    val status: String, // PRESENT, ABSENT, LATE, EXCUSED
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exam_results",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["examName"])
    ]
)
data class ExamResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val examName: String,
    val subject: String,
    val obtainedMarks: Double,
    val fullMarks: Double = 100.0,
    val examDate: String = "",
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fee_payments",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["studentId"]),
        Index(value = ["year", "month"])
    ]
)
data class FeePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val year: Int,
    val month: Int, // 1..12
    val amountPaid: Double,
    val paymentDate: String, // yyyy-MM-dd
    val paymentMethod: String = "নগদ",
    val receiptNo: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class AttendanceStatus(val key: String, val labelBn: String, val shortBn: String) {
    PRESENT("PRESENT", "উপস্থিত", "উ"),
    ABSENT("ABSENT", "অনুপস্থিত", "অ"),
    LATE("LATE", "বিলম্ব", "বি"),
    EXCUSED("EXCUSED", "ছুটি", "ছু");

    companion object {
        fun fromKey(key: String?): AttendanceStatus? =
            entries.firstOrNull { it.key == key }
    }
}

@Entity(
    tableName = "admission_applications",
    indices = [
        Index(value = ["applicationCode"], unique = true),
        Index(value = ["status"])
    ]
)
data class AdmissionApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationCode: String,
    val fullName: String,
    val className: String,
    val section: String = "",
    val gender: String = "ছাত্র",
    val guardianName: String,
    val guardianPhone: String,
    val address: String = "",
    val dateOfBirth: String = "",
    val bloodGroup: String = "",
    val previousSchool: String = "",
    val photoUri: String? = null,
    val notes: String = "",
    val status: String = AdmissionStatus.PENDING.key,
    val submittedAt: Long = System.currentTimeMillis()
)

enum class AdmissionStatus(val key: String, val labelBn: String) {
    PENDING("PENDING", "অপেক্ষমাণ"),
    APPROVED("APPROVED", "অনুমোদিত"),
    REJECTED("REJECTED", "বাতিল");

    companion object {
        fun fromKey(key: String?): AdmissionStatus =
            entries.firstOrNull { it.key == key } ?: PENDING
    }
}

@Entity(
    tableName = "exam_schedules",
    indices = [
        Index(value = ["examDate"]),
        Index(value = ["className"])
    ]
)
data class ExamScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String,
    val className: String = "",
    val fullMarks: Double = 100.0,
    val examDate: String,
    val examTime: String = "",
    val syllabus: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "class_routines",
    indices = [
        Index(value = ["dayOfWeek"]),
        Index(value = ["className"])
    ]
)
data class ClassRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayOfWeek: Int, // 0=Sat, 1=Sun, 2=Mon, 3=Tue, 4=Wed, 5=Thu, 6=Fri
    val startTime: String,
    val endTime: String = "",
    val subject: String,
    val className: String = "", // "" means all classes
    val roomOrBatch: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

object RoutineDays {
    val fullNamesBn = listOf(
        "শনিবার", "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার"
    )
    val shortNamesBn = listOf(
        "শনি", "রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র"
    )

    fun labelBn(dayOfWeek: Int): String = fullNamesBn.getOrElse(dayOfWeek) { "শনিবার" }

    fun shortLabelBn(dayOfWeek: Int): String = shortNamesBn.getOrElse(dayOfWeek) { "শনি" }

    fun todayDayIndex(): Int {
        return when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.SATURDAY -> 0
            java.util.Calendar.SUNDAY -> 1
            java.util.Calendar.MONDAY -> 2
            java.util.Calendar.TUESDAY -> 3
            java.util.Calendar.WEDNESDAY -> 4
            java.util.Calendar.THURSDAY -> 5
            java.util.Calendar.FRIDAY -> 6
            else -> 0
        }
    }
}
