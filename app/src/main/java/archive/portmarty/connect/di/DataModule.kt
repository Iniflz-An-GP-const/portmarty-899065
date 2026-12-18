package archive.portmarty.connect.di

import archive.portmarty.connect.data.repository.GhvmrktOverlayRepository
import archive.portmarty.connect.data.repository.CartRepository
import archive.portmarty.connect.data.repository.OnboardingRepository
import archive.portmarty.connect.data.repository.OrderRepository
import archive.portmarty.connect.data.repository.ProductRepository

import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

val dataModule = module {
    includes(databaseModule, dataStoreModule)

    single {
        OnboardingRepository(
            onboardingDataStoreManager = get(),
            coroutineDispatcher = get(named("IO"))
        )
    }

    single { ProductRepository() }

    single {
        GhvmrktOverlayRepository(
            context = androidContext(),
            coroutineDispatcher = get(named("IO"))
        )
    }

    single {
        CartRepository(
            cartItemDao = get(),
            coroutineDispatcher = get(named("IO"))
        )
    }

    single {
        OrderRepository(
            orderDao = get(),
            coroutineDispatcher = get(named("IO"))
        )
    }
}