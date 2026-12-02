package com.example.medivault.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "members")
data class Member(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val age: Int,
    val gender: String, // Nam, Nữ, Khác
    val height: String, // e.g. "170 cm"
    val weight: String, // e.g. "65 kg"
    val allergies: String, // Dị ứng
    val underlyingDiseases: String, // Các bệnh đang có (danh sách cách nhau dấu phẩy hoặc tự do)
    val medicalHistory: String = "",
    val bloodType: String = ""
)

@Entity(
    tableName = "prescriptions",
    foreignKeys = [
        ForeignKey(
            entity = Member::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["memberId"])]
)
data class Prescription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val imagePath: String, // Path to local internal storage file
    val date: String, // Date doctor prescribed
    val notes: String = ""
)

@Entity(
    tableName = "medications",
    foreignKeys = [
        ForeignKey(
            entity = Member::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["memberId"])]
)
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val prescriptionId: Long? = null, // link to prescription if scanned
    val name: String,
    val dosage: String, // e.g. "1 pill"
    val frequency: String, // e.g. "Twice daily"
    val status: String = "Active", // Active, Inactive
    val dateAdded: String,
    val disease: String = "", // Bệnh đang sử dụng thuốc này điều trị
    val imagePath: String? = null
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = Member::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["memberId"]),
        Index(value = ["medicationId"])
    ]
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val medicationId: Long,
    val time: String, // e.g., "08:00"
    val daysOfWeek: String, // e.g., "2,3,4,5,6,7,8" (Monday to Sunday)
    val isActive: Boolean = true
)

@Entity(
    tableName = "health_metrics",
    foreignKeys = [
        ForeignKey(
            entity = Member::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["memberId"])]
)
data class HealthMetric(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val type: String, // e.g., "Huyết áp", "Đường huyết", "Cân nặng"
    val value: Double,
    val valueSecondary: Double? = null, // Diastolic for blood pressure
    val date: String,
    val notes: String = ""
)
