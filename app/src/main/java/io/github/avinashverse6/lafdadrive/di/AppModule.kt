/*
 * LafdaDrive - personal offline organiser for online drama/disputes.
 * Copyright (C) 2026 Avinash
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.avinashverse6.lafdadrive.di

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.security.crypto.MasterKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.avinashverse6.lafdadrive.data.local.AppDatabase
import io.github.avinashverse6.lafdadrive.data.local.dao.AttachmentDao
import io.github.avinashverse6.lafdadrive.data.local.dao.CrossRefDao
import io.github.avinashverse6.lafdadrive.data.local.dao.LafdaDao
import io.github.avinashverse6.lafdadrive.data.local.dao.ProfileDao
import net.sqlcipher.database.SupportFactory
import java.security.SecureRandom
import javax.inject.Singleton

/**
 * Hilt module providing the encrypted database and its DAOs.
 *
 * Security notes:
 * - The Room database is encrypted with SQLCipher. The 32-byte passphrase
 *   is generated once with [SecureRandom] and stored in
 *   EncryptedSharedPreferences, whose values are encrypted with a key
 *   held in the Android Keystore.
 * - The same EncryptedSharedPreferences file holds the PIN salt + hash
 *   (see PinManager). The PIN itself is never stored.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val PREFS_NAME = "lafdadrive_secure"
    private const val KEY_DB_PASSPHRASE = "db_passphrase"
    private const val DATABASE_NAME = "lafdadrive.db"

    @Provides
    @Singleton
    fun provideSecurePreferences(
        @ApplicationContext context: Context
    ): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        prefs: SharedPreferences
    ): AppDatabase {
        val passphrase = getOrCreatePassphrase(prefs)
        val factory = SupportFactory(passphrase)
        return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .openHelperFactory(factory)
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    /**
     * v1 -> v2: audio import. Attachments gained a nullable
     * [Attachment.profileId] (so audio can belong to a person instead of
     * a Lafda), the original file name and the audio duration.
     * Existing rows keep working: profileId NULL means Lafda-scoped.
     */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE attachments ADD COLUMN profileId INTEGER")
            db.execSQL("ALTER TABLE attachments ADD COLUMN displayName TEXT")
            db.execSQL("ALTER TABLE attachments ADD COLUMN durationMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_attachments_profileId " +
                    "ON attachments (profileId)"
            )
        }
    }

    private fun getOrCreatePassphrase(prefs: SharedPreferences): ByteArray {
        val stored = prefs.getString(KEY_DB_PASSPHRASE, null)
        if (stored != null) {
            return Base64.decode(stored, Base64.NO_WRAP)
        }
        val passphrase = ByteArray(32)
        SecureRandom().nextBytes(passphrase)
        prefs.edit()
            .putString(KEY_DB_PASSPHRASE, Base64.encodeToString(passphrase, Base64.NO_WRAP))
            .apply()
        return passphrase
    }

    @Provides
    fun provideProfileDao(db: AppDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideLafdaDao(db: AppDatabase): LafdaDao = db.lafdaDao()

    @Provides
    fun provideAttachmentDao(db: AppDatabase): AttachmentDao = db.attachmentDao()

    @Provides
    fun provideCrossRefDao(db: AppDatabase): CrossRefDao = db.crossRefDao()
}
