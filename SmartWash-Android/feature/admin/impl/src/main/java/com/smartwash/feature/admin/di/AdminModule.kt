package com.smartwash.feature.admin.di

import com.smartwash.feature.admin.api.AdminServiceApi
import com.smartwash.feature.admin.repository.AdminRepository
import com.smartwash.feature.admin.repository.AdminRepositoryImpl
import dagger.Binds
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

/**
 * admin 域仓库绑定：接口 → 实现。
 * 缺此 @Binds 时 Hilt 依赖图报 MissingBinding（仅 full 变体暴露，因验证码页为 full 专属）。
 */
@Module
@InstallIn(SingletonComponent::class)
interface AdminRepositoryModule {

    @Binds
    @Singleton
    fun bindAdminRepository(impl: AdminRepositoryImpl): AdminRepository
}
