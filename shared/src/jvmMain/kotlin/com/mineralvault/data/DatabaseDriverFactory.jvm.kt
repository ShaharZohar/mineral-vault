package com.mineralvault.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mineralvault.db.MineralVaultDb

actual class DatabaseDriverFactory(
    private val jdbcUrl: String = JdbcSqliteDriver.IN_MEMORY
) {
    actual fun createDriver(): SqlDriver {
        val driver = JdbcSqliteDriver(jdbcUrl)
        MineralVaultDb.Schema.create(driver)
        return driver
    }
}
