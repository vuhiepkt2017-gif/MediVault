package com.example.medivault.data.repository

import com.example.medivault.data.database.Member
import com.example.medivault.data.database.MemberDao
import com.example.medivault.data.database.Medication
import com.example.medivault.data.database.Prescription
import com.example.medivault.data.database.Reminder
import com.example.medivault.data.database.HealthMetric
import kotlinx.coroutines.flow.Flow

class HealthRepository(private val memberDao: MemberDao) {

    val allMembers: Flow<List<Member>> = memberDao.getAllMembers()

    fun getMemberById(memberId: Long): Flow<Member?> = memberDao.getMemberById(memberId)

    suspend fun insertMember(member: Member): Long = memberDao.insertMember(member)

    suspend fun updateMember(member: Member) = memberDao.updateMember(member)

    suspend fun deleteMember(member: Member) = memberDao.deleteMember(member)

    fun getPrescriptionsByMember(memberId: Long): Flow<List<Prescription>> =
        memberDao.getPrescriptionsByMember(memberId)

    suspend fun insertPrescription(prescription: Prescription): Long =
        memberDao.insertPrescription(prescription)

    suspend fun deletePrescription(prescription: Prescription) =
        memberDao.deletePrescription(prescription)

    fun getMedicationsByMember(memberId: Long): Flow<List<Medication>> =
        memberDao.getMedicationsByMember(memberId)

    suspend fun insertMedication(medication: Medication): Long =
        memberDao.insertMedication(medication)

    suspend fun updateMedication(medication: Medication) =
        memberDao.updateMedication(medication)

    suspend fun deleteMedication(medication: Medication) =
        memberDao.deleteMedication(medication)

    // Reminder Repository Operations
    fun getRemindersByMember(memberId: Long): Flow<List<Reminder>> = memberDao.getRemindersByMember(memberId)
    fun getRemindersByMedication(medicationId: Long): Flow<List<Reminder>> = memberDao.getRemindersByMedication(medicationId)
    fun getAllReminders(): Flow<List<Reminder>> = memberDao.getAllReminders()
    suspend fun insertReminder(reminder: Reminder): Long = memberDao.insertReminder(reminder)
    suspend fun updateReminder(reminder: Reminder) = memberDao.updateReminder(reminder)
    suspend fun deleteReminder(reminder: Reminder) = memberDao.deleteReminder(reminder)

    // Health Metric Repository Operations
    fun getHealthMetricsByMember(memberId: Long): Flow<List<HealthMetric>> = memberDao.getHealthMetricsByMember(memberId)
    suspend fun insertHealthMetric(metric: HealthMetric): Long = memberDao.insertHealthMetric(metric)
    suspend fun deleteHealthMetric(metric: HealthMetric) = memberDao.deleteHealthMetric(metric)
}
