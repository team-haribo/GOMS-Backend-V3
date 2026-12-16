package com.teamharibo.goms.domain.late.service.impl

import com.teamharibo.goms.domain.late.dto.response.InternalLateListResponse
import com.teamharibo.goms.domain.late.dto.response.InternalLateStudentResponse
import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.late.service.InternalLateListService
import com.teamharibo.goms.domain.studentcouncil.exception.InvalidInternalSecretException
import com.teamharibo.goms.global.log.LogFormat
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate

@Service
@Transactional(readOnly = true)
class InternalLateListServiceImpl(
    private val lateRepository: LateRepository,
    private val clock: Clock,
    @Value("\${internal.discord.secret}")
    private val expectedInternalSecret: String
) : InternalLateListService {

    private val log = LoggerFactory.getLogger(InternalLateListServiceImpl::class.java)

    override fun list(internalSecret: String?, date: LocalDate?): InternalLateListResponse {
        if (!matchesSecret(internalSecret)) {
            log.warn(
                LogFormat.message(
                    domain = "LATE",
                    event = "내부 지각 목록 조회 실패",
                    "reason" to "내부 secret 불일치"
                )
            )
            throw InvalidInternalSecretException()
        }

        val target = date ?: LocalDate.now(clock)
        val lates = lateRepository.findAllByComingAtRangeWithMember(
            target.atStartOfDay(),
            target.plusDays(1).atStartOfDay()
        )

        log.info(
            LogFormat.message(
                domain = "LATE",
                event = "내부 지각 목록 조회",
                "date" to target,
                "count" to lates.size
            )
        )

        return InternalLateListResponse(
            date = target,
            students = lates
                .map {
                    InternalLateStudentResponse(
                        name = it.member.name,
                        grade = it.member.grade,
                        department = it.member.department,
                        lateCount = it.lateCount,
                        comingAt = it.comingAt
                    )
                }
                .sortedWith(compareBy({ it.grade }, { it.department }, { it.name }))
        )
    }

    private fun matchesSecret(internalSecret: String?): Boolean {
        if (internalSecret == null) return false
        return MessageDigest.isEqual(
            internalSecret.toByteArray(Charsets.UTF_8),
            expectedInternalSecret.toByteArray(Charsets.UTF_8)
        )
    }
}
