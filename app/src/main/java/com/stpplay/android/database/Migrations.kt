package com.stpplay.android.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migrações do banco a partir da versão 12 (baseline).
 *
 * Os esquemas das versões 1–11 nunca foram exportados, então instalações nessas versões
 * ainda são recriadas do zero (ver [AppDatabase.LEGACY_VERSIONS]). A partir da 12, o esquema
 * é exportado em app/schemas/ e TODA mudança de entidade exige:
 *   1. subir `version` em @Database;
 *   2. adicionar aqui uma Migration(n, n + 1) com o SQL correspondente;
 *   3. registrá-la em [ALL_MIGRATIONS];
 *   4. commitar o novo JSON gerado em app/schemas/.
 *
 * Exemplo (adicionar coluna nullable):
 *
 * val MIGRATION_12_13 = object : Migration(12, 13) {
 *     override fun migrate(db: SupportSQLiteDatabase) {
 *         db.execSQL("ALTER TABLE `channels` ADD COLUMN `backdrop` TEXT")
 *     }
 * }
 */
/**
 * 12 → 13: profileId passa a fazer parte da chave primária de `reminders`.
 * Antes, dois perfis não podiam ter lembrete para o mesmo programa (o segundo sobrescrevia o primeiro).
 * SQLite não altera chave primária, então a tabela é recriada e os dados copiados.
 */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders_new` (" +
                "`streamId` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`startTimestamp` INTEGER NOT NULL, `profileId` TEXT NOT NULL, " +
                "PRIMARY KEY(`streamId`, `startTimestamp`, `profileId`))"
        )
        db.execSQL(
            "INSERT INTO `reminders_new` (`streamId`, `title`, `startTimestamp`, `profileId`) " +
                "SELECT `streamId`, `title`, `startTimestamp`, `profileId` FROM `reminders`"
        )
        db.execSQL("DROP TABLE `reminders`")
        db.execSQL("ALTER TABLE `reminders_new` RENAME TO `reminders`")
    }
}

val ALL_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_12_13,
)
