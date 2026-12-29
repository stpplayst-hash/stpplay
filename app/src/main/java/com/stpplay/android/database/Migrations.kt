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

/**
 * 13 → 14: remove a tabela de busca `channels_fts` (FTS4). A pesquisa passou a ser feita em memória,
 * sem acentos e por trechos de palavra, e a tabela só custava tempo: era preenchida a cada
 * atualização da lista (dezenas de milhares de linhas) e nunca lida. O DROP também apaga as
 * tabelas internas do FTS (_content, _segments, _segdir, _docsize, _stat).
 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `channels_fts`")
    }
}

/**
 * 14 → 15: coluna `completed` em `playback_positions`. Marca filmes/séries vistos até ao fim
 * ("Assistido"). Todas as linhas existentes ficam com 0 (não visto).
 */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `playback_positions` ADD COLUMN `completed` INTEGER NOT NULL DEFAULT 0")
    }
}

val ALL_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_12_13,
    MIGRATION_13_14,
    MIGRATION_14_15,
)
