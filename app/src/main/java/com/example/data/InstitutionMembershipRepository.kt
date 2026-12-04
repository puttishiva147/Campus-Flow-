package com.example.data

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

data class InstitutionMembership(
    val institutionId: String,
    val institutionName: String,
    val institutionType: String,
    val uid: String,
    val email: String,
    val role: String,
    val departmentId: String,
    val classId: String
)

suspend fun getMyInstitutionMembership(): InstitutionMembership? {
    val result = FirebaseFunctions.getInstance()
        .getHttpsCallable("getMyInstitutionMembership")
        .call()
        .await()
    val payload = result.data as? Map<*, *> ?: return null
    val member = payload["membership"] as? Map<*, *> ?: return null
    return InstitutionMembership(
        institutionId = member["institutionId"]?.toString().orEmpty(),
        institutionName = member["institutionName"]?.toString() ?: "Institution",
        institutionType = member["institutionType"]?.toString() ?: "college",
        uid = member["uid"]?.toString().orEmpty(),
        email = member["email"]?.toString().orEmpty(),
        role = member["role"]?.toString() ?: "student",
        departmentId = member["departmentId"]?.toString().orEmpty(),
        classId = member["classId"]?.toString().orEmpty()
    )
}
