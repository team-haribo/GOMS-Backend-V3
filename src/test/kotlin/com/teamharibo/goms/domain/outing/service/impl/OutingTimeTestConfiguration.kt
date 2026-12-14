package com.teamharibo.goms.domain.outing.service.impl

import com.teamharibo.goms.domain.outing.util.OutingTimeValidator
import com.teamharibo.goms.global.config.OutingTimeConfig
import io.mockk.mockk
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import java.time.Clock
import java.time.ZoneId

/**
 * 동시성 테스트는 상태 경합만 검증하므로, 실행 시각과 회원 기수에 따라 결과가 달라지지 않도록
 * 외출 가능 시간 검증을 통과시키는 OutingTimeValidator와 Asia/Seoul Clock을 제공한다.
 * QR 복귀가 실행 시각에 따라 지각으로 처리되지 않도록 테스트 클래스에서 END_TIME_PROPERTY를 함께 지정한다.
 * 외출 가능 시간 검증과 지각 복귀 경계는 OutingTimeValidatorTest와 QrComingServiceImplTest에서 다룬다.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(OutingTimeConfig::class)
class OutingTimeTestConfiguration {

    @Bean
    fun clock(): Clock = Clock.system(ZoneId.of("Asia/Seoul"))

    @Bean
    fun outingTimeValidator(): OutingTimeValidator = mockk(relaxed = true)

    companion object {
        const val END_TIME_PROPERTY = "outing.time.end-time=23:59:59"
    }
}
