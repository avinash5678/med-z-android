package com.example.util

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType) {
    val code = (exception as? FirebaseFirestoreException)?.code?.name ?: exception.javaClass.simpleName
    Log.e("FirestoreError", operationType.value + " failed (" + code + ")")
}
