package com.smartwash.feature.admin.di

import com.smartwash.common.ui.navigation.NavGraphContributor
import com.smartwash.feature.admin.ui.adminGraph
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** admin 域图贡献者（管理小工具主页 + 验证码查询页，full 专属）。 */
@Module
@InstallIn(SingletonComponent::class)
object AdminGraphModule {

    @Provides
    @IntoSet
    fun provideAdminGraph(): NavGraphContributor = NavGraphContributor { nc ->
        adminGraph(nc)
    }
}
