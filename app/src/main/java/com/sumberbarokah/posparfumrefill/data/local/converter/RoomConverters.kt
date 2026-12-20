package com.sumberbarokah.posparfumrefill.data.local.converter

import androidx.room.TypeConverter
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole

/**
 * TypeConverter Room untuk enum domain inti.
 * Tidak menyimpan Float/Double maupun serialisasi rahasia.
 */
class RoomConverters {
    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole = UserRole.valueOf(value)

    @TypeConverter
    fun fromTenantStatus(value: TenantStatus): String = value.name

    @TypeConverter
    fun toTenantStatus(value: String): TenantStatus = TenantStatus.valueOf(value)

    @TypeConverter
    fun fromPlanCode(value: PlanCode): String = value.name

    @TypeConverter
    fun toPlanCode(value: String): PlanCode = PlanCode.valueOf(value)

    @TypeConverter
    fun fromSubscriptionStatus(value: SubscriptionStatus): String = value.name

    @TypeConverter
    fun toSubscriptionStatus(value: String): SubscriptionStatus = SubscriptionStatus.valueOf(value)
}
