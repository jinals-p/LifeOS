package com.lifeos.data.repository

import android.database.sqlite.SQLiteException
import com.lifeos.domain.model.LocalDataException

internal suspend inline fun <T> databaseOperation(crossinline operation: suspend () -> T): T = try {
    operation()
} catch (error: SQLiteException) {
    throw LocalDataException("Local database operation failed", error)
}
