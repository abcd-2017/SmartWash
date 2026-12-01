package com.smartwash.feature.admin.di

import com.smartwash.feature.admin.api.AdminServiceApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

/**
 * admin 域网络供给：Retrofit 实例由 common:network 的 NetworkModule 提供。
 */
@Module
@InstallIn(SingletonComponent::class)
object AdminApiModule {

    @Provides
    @Singleton
    fun provideAdminServiceApi(retrofit: Retrofit): AdminServiceApi =
        retrofit.create(AdminServiceApi::class.java)
}
