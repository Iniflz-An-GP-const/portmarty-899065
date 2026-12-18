package archive.portmarty.connect.di

import androidx.room.Room
import archive.portmarty.connect.data.database.GhvmrktAppDatabase
import org.koin.dsl.module

private const val DB_NAME = "avmct_db"

val databaseModule = module {
    single {
        Room.databaseBuilder(
            context = get(),
            klass = GhvmrktAppDatabase::class.java,
            name = DB_NAME
        ).build()
    }

    single { get<GhvmrktAppDatabase>().cartItemDao() }

    single { get<GhvmrktAppDatabase>().orderDao() }
}