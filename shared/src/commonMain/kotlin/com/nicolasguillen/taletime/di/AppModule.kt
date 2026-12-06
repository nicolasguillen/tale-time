package com.nicolasguillen.taletime.di

import com.nicolasguillen.taletime.data.ContentSource
import com.nicolasguillen.taletime.data.HostedStoryLibrary
import com.nicolasguillen.taletime.data.RevenueCatKeys
import com.nicolasguillen.taletime.data.RevenueCatPurchases
import com.nicolasguillen.taletime.data.local.DataStoreSettingsRepository
import com.nicolasguillen.taletime.data.local.RoomProgressRepository
import com.nicolasguillen.taletime.data.local.TaleTimeDatabase
import com.nicolasguillen.taletime.domain.NoPurchases
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.sellsSubscription
import com.nicolasguillen.taletime.feature.cover.CoverViewModel
import com.nicolasguillen.taletime.feature.parents.ParentsViewModel
import com.nicolasguillen.taletime.feature.reader.ReaderViewModel
import com.nicolasguillen.taletime.feature.shelf.ShelfViewModel
import com.nicolasguillen.taletime.feature.welcome.WelcomeViewModel
import com.nicolasguillen.taletime.platform.AgentFlags
import com.nicolasguillen.taletime.platform.BuildInfo
import com.nicolasguillen.taletime.platform.LibraryDirectory
import com.nicolasguillen.taletime.platform.deviceLanguages
import com.nicolasguillen.taletime.platform.platformModule
import com.nicolasguillen.taletime.resources.Res
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.FileSystem
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val dataModule =
    module {
        // Lives as long as the app: downloads and updates outlive the screen that started them.
        single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
        single<StoryLibrary> {
            val settings = get<SettingsRepository>()
            HostedStoryLibrary(
                http = get(),
                fileSystem = FileSystem.SYSTEM,
                directory = get<LibraryDirectory>().path,
                // Debug builds read every story as it is (`story publish draft`); release builds, the finished ones,
                // and so does a debug build taking the store screenshots (AgentFlags.production).
                source =
                    if (get<BuildInfo>().debug && !get<AgentFlags>().production) ContentSource.Draft else ContentSource.Production,
                readInsideTheApp = { path -> Res.readBytes("files/$path") },
                scope = get(),
                preferredLanguage = {
                    settings.settings
                        .first()
                        .language.code
                },
            )
        }
        single<ProgressRepository> { RoomProgressRepository(get<TaleTimeDatabase>().progress()) }
        single<SettingsRepository> { DataStoreSettingsRepository(get()) }
        // RevenueCat (docs/purchases.md), once the app sells the subscription: not this version ("Off in v1"), where it's
        // never started and nothing leaves the device, unless an agent turns it on in a debug build. Its Test Store in
        // debug builds, the App Store or Google Play in release builds; its paywall in the app's language from launch on.
        single<Purchases> {
            val build = get<BuildInfo>()
            if (!sellsSubscription(build.revenueCat, get<AgentFlags>().purchases)) return@single NoPurchases()
            RevenueCatPurchases(
                client = get(),
                apiKey = RevenueCatKeys.forBuild(debug = build.debug),
                languages = get<SettingsRepository>().settings.map { it.language },
                scope = get(),
            )
        }
    }

val featureModule =
    module {
        viewModelOf(::ShelfViewModel)
        viewModel { params ->
            CoverViewModel(storyId = params.get(), library = get(), purchases = get(), progress = get(), player = get(), paywall = get())
        }
        viewModel { params ->
            ReaderViewModel(
                storyId = params[0],
                restart = params[1],
                library = get(),
                progress = get(),
                settings = get(),
                player = get(),
                skipReading = get<AgentFlags>().skipReading,
                at = params.values.getOrNull(2) as String?,
                waitForCover = params.values.getOrNull(3) as Boolean? ?: false,
            )
        }
        viewModelOf(::ParentsViewModel)
        viewModel { WelcomeViewModel(settings = get(), library = get(), purchases = get(), device = deviceLanguages()) }
    }

/** All Koin modules, in the order they're loaded. */
val appModules = listOf(platformModule, dataModule, featureModule)
