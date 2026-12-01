package com.smartwash.feature.admin.di

import com.smartwash.common.utils.deeplink.DeepLinkContributor
import com.smartwash.common.utils.deeplink.DeepLinkRouteFactory
import com.smartwash.feature.admin.api.AdminRoute
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/**
 * admin 域深链贡献者（@IntoSet 汇入壳层 DeepLinkRegistry）。
 * host "admin" → AdminRoute.Home
 */
@Module
@InstallIn(SingletonComponent::class)
object AdminDeepLinkModule {

    @Provides
    @IntoSet
    fun provideAdminDeepLinkContributor(): DeepLinkContributor = DeepLinkContributor {
        mapOf(
            "admin" to DeepLinkRouteFactory { _, _ -> AdminRoute.Home },
        )
    }
}
