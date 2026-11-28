package com.lightning.browser.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ProtectedDomain(
    val domain: String,
    val title: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)

class ProtectedDomainDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "fireproof_domains.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_DOMAINS = "protected_domains"
        private const val COL_DOMAIN = "domain"
        private const val COL_TITLE = "title"
        private const val COL_ADDED_AT = "added_at"

        @Volatile
        private var instance: ProtectedDomainDatabase? = null

        fun getInstance(context: Context): ProtectedDomainDatabase {
            return instance ?: synchronized(this) {
                instance ?: ProtectedDomainDatabase(context).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DOMAINS (
                $COL_DOMAIN TEXT PRIMARY KEY NOT NULL,
                $COL_TITLE TEXT NOT NULL DEFAULT '',
                $COL_ADDED_AT INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun getAll(): List<ProtectedDomain> {
        val list = mutableListOf<ProtectedDomain>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_DOMAINS,
            arrayOf(COL_DOMAIN, COL_TITLE, COL_ADDED_AT),
            null, null, null, null,
            "$COL_ADDED_AT DESC",
        )
        cursor.use {
            val domainIdx = it.getColumnIndexOrThrow(COL_DOMAIN)
            val titleIdx = it.getColumnIndexOrThrow(COL_TITLE)
            val addedIdx = it.getColumnIndexOrThrow(COL_ADDED_AT)
            while (it.moveToNext()) {
                list.add(
                    ProtectedDomain(
                        domain = it.getString(domainIdx),
                        title = it.getString(titleIdx),
                        addedAt = it.getLong(addedIdx),
                    ),
                )
            }
        }
        return list
    }

    fun addDomain(domain: String, title: String = ""): Boolean {
        val clean = cleanDomain(domain)
        if (clean.isEmpty()) return false
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_DOMAIN, clean)
            put(COL_TITLE, title)
            put(COL_ADDED_AT, System.currentTimeMillis())
        }
        val rowId = db.insertWithOnConflict(
            TABLE_DOMAINS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        return rowId != -1L
    }

    fun removeDomain(domain: String): Boolean {
        val clean = cleanDomain(domain)
        val db = writableDatabase
        val count = db.delete(TABLE_DOMAINS, "$COL_DOMAIN = ?", arrayOf(clean))
        return count > 0
    }

    fun isProtected(domain: String): Boolean {
        val clean = cleanDomain(domain)
        if (clean.isEmpty()) return false
        val all = getAll()
        return all.any {
            clean == it.domain || clean.endsWith(".${it.domain}")
        }
    }

    fun clearAll() {
        val db = writableDatabase
        db.delete(TABLE_DOMAINS, null, null)
    }

    private fun cleanDomain(raw: String): String {
        return raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
    }
}
