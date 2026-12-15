package com.teamharibo.goms.domain.outing.service.impl

import com.teamharibo.goms.domain.common.enums.Action
import com.teamharibo.goms.domain.common.enums.Status
import com.teamharibo.goms.domain.outing.dto.request.QrToggleRequest
import com.teamharibo.goms.domain.outing.dto.response.QrComingResponse
import com.teamharibo.goms.domain.outing.exception.ComingTimeNotAllowedException
import com.teamharibo.goms.domain.outing.exception.NotOutingException
import com.teamharibo.goms.domain.outing.repository.OutingRepository
import com.teamharibo.goms.domain.outing.service.QrComingService
import com.teamharibo.goms.domain.outing.util.QrExpValidator
import com.teamharibo.goms.global.config.OutingTimeProperties
import com.teamharibo.goms.global.log.LogFormat
import com.teamharibo.goms.global.util.MemberUtil
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Service
class QrComingServiceImpl(
    private val memberUtil: MemberUtil,
    private val outingRepository: OutingRepository,
    private val outingTimeProperties: OutingTimeProperties,
    private val clock: Clock
) : QrComingService {

    private val log = LoggerFactory.getLogger(QrComingServiceImpl::class.java)

    @Transactional
    override fun coming(request: QrToggleRequest): QrComingResponse {
        QrExpValidator.validate(request.exp)

        val member = memberUtil.currentMemberForUpdate()
        val memberId = member.id!!
        val beforeStatus = member.status

        log.info(
            LogFormat.message(
                domain = "OUTING",
                event = "복귀 시도",
                "memberId" to member.id,
                "name" to member.name
            )
        )

        val active = outingRepository.findTopByMemberIdAndComingAtIsNullOrderByIdDesc(memberId)
            ?: run {
                log.warn(
                    LogFormat.message(
                        domain = "OUTING",
                        event = "복귀 실패",
                        "memberId" to member.id,
                        "name" to member.name,
                        "reason" to "활성 외출 없음"
                    )
                )
                throw NotOutingException()
            }

        val now = LocalDateTime.now(clock)

        // 외출일의 종료 시각(19:25:00)과 같은 초까지만 복귀를 허용합니다.
        // 19:25:01부터는 복귀를 거부하고, 미복귀 외출은 LateAutoCreateJob이 지각으로 처리합니다.
        val deadline = active.outingAt.toLocalDate().atTime(outingTimeProperties.endTime)
        if (now.truncatedTo(ChronoUnit.SECONDS).isAfter(deadline)) {
            log.warn(
                LogFormat.message(
                    domain = "OUTING",
                    event = "복귀 실패",
                    "memberId" to member.id,
                    "name" to member.name,
                    "reason" to "복귀 가능 시간 지남",
                    "outingId" to active.id,
                    "deadline" to deadline,
                    "now" to now
                )
            )
            throw ComingTimeNotAllowedException()
        }

        active.comingAt = now
        member.status = Status.COMING

        log.info(
            LogFormat.message(
                domain = "OUTING",
                event = "복귀 처리",
                "memberId" to member.id,
                "name" to member.name,
                "status" to LogFormat.transition(beforeStatus, member.status),
                "outingId" to active.id
            )
        )

        return QrComingResponse(
            action = Action.IN,
            outingId = active.id!!,
            status = member.status,
            comingAt = now,
            lateCreated = false,
            lateId = null
        )
    }
}
