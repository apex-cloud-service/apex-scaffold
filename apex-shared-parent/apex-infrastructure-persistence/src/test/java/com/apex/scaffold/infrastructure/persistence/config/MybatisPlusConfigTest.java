package com.apex.scaffold.infrastructure.persistence.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.infrastructure.persistence.datapermission.MdcDataScopeProvider;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

class MybatisPlusConfigTest {

    @Test
    void registersTenantInterceptorWhenTenantIsolationIsEnabled() {
        MybatisPlusConfig config = new MybatisPlusConfig(new DatabaseProperties(), true);

        MybatisPlusInterceptor interceptor = config.mybatisPlusInterceptor(new MdcDataScopeProvider());

        assertThat(interceptor.getInterceptors()).anyMatch(TenantLineInnerInterceptor.class::isInstance);
    }

    @Test
    void doesNotRegisterTenantInterceptorWhenTenantIsolationIsDisabled() {
        MybatisPlusConfig config = new MybatisPlusConfig(new DatabaseProperties(), false);

        MybatisPlusInterceptor interceptor = config.mybatisPlusInterceptor(new MdcDataScopeProvider());

        assertThat(interceptor.getInterceptors()).noneMatch(TenantLineInnerInterceptor.class::isInstance);
    }

    @Test
    void tenantIsolationDefaultValueIsEnabledWhenPropertyMissing() throws NoSuchMethodException {
        var tenantParameter = MybatisPlusConfig.class.getDeclaredConstructor(DatabaseProperties.class, boolean.class)
                .getParameters()[1];
        Value value = tenantParameter.getAnnotation(Value.class);

        assertThat(value).as("租户开关必须通过 @Value 声明缺省值").isNotNull();
        assertThat(value.value()).isEqualTo("${apex.tenant.enabled:true}");
    }

    @Test
    void registersMysqlPaginationInterceptorLast() {
        MybatisPlusConfig config = new MybatisPlusConfig(new DatabaseProperties(), true);

        MybatisPlusInterceptor interceptor = config.mybatisPlusInterceptor(new MdcDataScopeProvider());

        assertThat(interceptor.getInterceptors())
                .isNotEmpty()
                .last()
                .isInstanceOfSatisfying(
                        PaginationInnerInterceptor.class,
                        pagination -> assertThat(pagination.getDbType()).isEqualTo(DbType.MYSQL));
    }
}
