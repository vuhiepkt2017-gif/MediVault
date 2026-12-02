package com.example.medivault.data.repository

  import com.example.medivault.data.database.Member
  import com.example.medivault.data.database.Medication
  import com.example.medivault.data.database.Reminder
  import com.example.medivault.data.database.HealthMetric
  import com.example.medivault.data.database.MemberDao
  import com.google.firebase.firestore.FirebaseFirestore
  import kotlinx.coroutines.CoroutineScope
  import kotlinx.coroutines.Dispatchers
  import kotlinx.coroutines.launch

  class FirebaseSyncManager(private val memberDao: MemberDao) {

      private val firestore = FirebaseFirestore.getInstance()

      fun syncFromCloud(userId: String, scope: CoroutineScope) {
          firestore.collection("users")
              .document(userId)
              .collection("members")
              .get()
              .addOnSuccessListener { membersSnapshot ->
                  scope.launch(Dispatchers.IO) {
                      for (doc in membersSnapshot.documents) {
                          val id = doc.id.toLongOrNull() ?: continue
                          val member = Member(
                              id = id,
                              name = doc.getString("name") ?: "",
                              age = doc.getLong("age")?.toInt() ?: 0,
                              gender = doc.getString("gender") ?: "",
                              height = doc.getString("height") ?: "",
                              weight = doc.getString("weight") ?: "",
                              allergies = doc.getString("allergies") ?: "",
                              underlyingDiseases = doc.getString("underlyingDiseases") ?: ""
                          )
                          memberDao.insertMember(member)

                          // Pull medications for this member
                          firestore.collection("users")
                              .document(userId)
                              .collection("members")
                              .document(doc.id)
                              .collection("medications")
                              .get()
                              .addOnSuccessListener { medsSnapshot ->
                                  scope.launch(Dispatchers.IO) {
                                      for (medDoc in medsSnapshot.documents) {
                                          val medId = medDoc.id.toLongOrNull() ?: continue
                                          val med = Medication(
                                              id = medId,
                                              memberId = id,
                                              name = medDoc.getString("name") ?: "",
                                              dosage = medDoc.getString("dosage") ?: "",
                                              frequency = medDoc.getString("frequency") ?: "",
                                              disease = medDoc.getString("disease") ?: "",
                                              status = medDoc.getString("status") ?: "Active",
                                              dateAdded = medDoc.getString("dateAdded") ?: "",
                                              imagePath = medDoc.getString("imagePath")
                                          )
                                          memberDao.insertMedication(med)
                                      }
                                  }
                              }

                          // Pull reminders for this member
                          firestore.collection("users")
                              .document(userId)
                              .collection("members")
                              .document(doc.id)
                              .collection("reminders")
                              .get()
                              .addOnSuccessListener { remindersSnapshot ->
                                  scope.launch(Dispatchers.IO) {
                                      for (remDoc in remindersSnapshot.documents) {
                                          val remId = remDoc.id.toLongOrNull() ?: continue
                                          val reminder = Reminder(
                                              id = remId,
                                              memberId = id,
                                              medicationId = remDoc.getLong("medicationId") ?: 0L,
                                              time = remDoc.getString("time") ?: "08:00",
                                              daysOfWeek = remDoc.getString("daysOfWeek") ?: "2,3,4,5,6,7,8",
                                              isActive = remDoc.getBoolean("isActive") ?: true
                                          )
                                          memberDao.insertReminder(reminder)
                                      }
                                  }
                              }

                          // Pull health metrics for this member
                          firestore.collection("users")
                              .document(userId)
                              .collection("members")
                              .document(doc.id)
                              .collection("health_metrics")
                              .get()
                              .addOnSuccessListener { metricsSnapshot ->
                                  scope.launch(Dispatchers.IO) {
                                      for (metDoc in metricsSnapshot.documents) {
                                          val metId = metDoc.id.toLongOrNull() ?: continue
                                          val metric = HealthMetric(
                                              id = metId,
                                              memberId = id,
                                              type = metDoc.getString("type") ?: "",
                                              value = metDoc.getDouble("value") ?: 0.0,
                                              valueSecondary = metDoc.getDouble("valueSecondary"),
                                              date = metDoc.getString("date") ?: "",
                                              notes = metDoc.getString("notes") ?: ""
                                          )
                                          memberDao.insertHealthMetric(metric)
                                      }
                                  }
                              }
                      }
                  }
              }
      }

      fun pushMember(userId: String, member: Member, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              val data = hashMapOf(
                  "name" to member.name,
                  "age" to member.age,
                  "gender" to member.gender,
                  "height" to member.height,
                  "weight" to member.weight,
                  "allergies" to member.allergies,
                  "underlyingDiseases" to member.underlyingDiseases
              )
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(member.id.toString())
                  .set(data)
          }
      }

      fun deleteMember(userId: String, member: Member, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(member.id.toString())
                  .delete()
          }
      }

      fun deleteMedication(userId: String, medication: Medication, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(medication.memberId.toString())
                  .collection("medications")
                  .document(medication.id.toString())
                  .delete()
          }
      }

      fun pushMedication(userId: String, medication: Medication, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              val data = hashMapOf(
                  "name" to medication.name,
                  "dosage" to medication.dosage,
                  "frequency" to medication.frequency,
                  "disease" to medication.disease,
                  "status" to medication.status,
                  "dateAdded" to medication.dateAdded,
                  "imagePath" to medication.imagePath
              )
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(medication.memberId.toString())
                  .collection("medications")
                  .document(medication.id.toString())
                  .set(data)
          }
      }

      fun pushReminder(userId: String, reminder: Reminder, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              val data = hashMapOf(
                  "medicationId" to reminder.medicationId,
                  "time" to reminder.time,
                  "daysOfWeek" to reminder.daysOfWeek,
                  "isActive" to reminder.isActive
              )
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(reminder.memberId.toString())
                  .collection("reminders")
                  .document(reminder.id.toString())
                  .set(data)
          }
      }

      fun deleteReminder(userId: String, reminder: Reminder, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(reminder.memberId.toString())
                  .collection("reminders")
                  .document(reminder.id.toString())
                  .delete()
          }
      }

      fun pushHealthMetric(userId: String, metric: HealthMetric, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              val data = hashMapOf(
                  "type" to metric.type,
                  "value" to metric.value,
                  "valueSecondary" to metric.valueSecondary,
                  "date" to metric.date,
                  "notes" to metric.notes
              )
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(metric.memberId.toString())
                  .collection("health_metrics")
                  .document(metric.id.toString())
                  .set(data)
          }
      }

      fun deleteHealthMetric(userId: String, metric: HealthMetric, scope: CoroutineScope) {
          scope.launch(Dispatchers.IO) {
              firestore.collection("users")
                  .document(userId)
                  .collection("members")
                  .document(metric.memberId.toString())
                  .collection("health_metrics")
                  .document(metric.id.toString())
                  .delete()
          }
      }
  }
