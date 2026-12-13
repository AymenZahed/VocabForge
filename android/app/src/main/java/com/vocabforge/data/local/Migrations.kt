package com.vocabforge.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE meaning ADD COLUMN register TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE meaning ADD COLUMN definitionLanguage TEXT NOT NULL DEFAULT 'en'")
        db.execSQL("ALTER TABLE meaning ADD COLUMN source TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE meaning ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE meaning ADD COLUMN synonyms TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE meaning ADD COLUMN antonyms TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE meaning ADD COLUMN collocations TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE meaning ADD COLUMN wordForms TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE meaning ADD COLUMN origin TEXT NOT NULL DEFAULT 'USER'")

        db.execSQL("ALTER TABLE example ADD COLUMN contextType TEXT NOT NULL DEFAULT 'GENERAL'")
        db.execSQL("ALTER TABLE example ADD COLUMN origin TEXT NOT NULL DEFAULT 'USER'")

        db.execSQL("ALTER TABLE media ADD COLUMN altText TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE media ADD COLUMN origin TEXT NOT NULL DEFAULT 'BACKEND'")

        db.execSQL("ALTER TABLE review_state ADD COLUMN stability REAL")
        db.execSQL("ALTER TABLE review_state ADD COLUMN difficulty REAL")
        db.execSQL("ALTER TABLE review_state ADD COLUMN firstReviewedAt INTEGER")

        db.execSQL("ALTER TABLE review_log ADD COLUMN previousState TEXT")
    }
}


val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE media ADD COLUMN meaningId INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_media_meaningId ON media (meaningId)")
    }
}
