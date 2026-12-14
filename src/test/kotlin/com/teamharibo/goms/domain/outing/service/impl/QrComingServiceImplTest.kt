package com.teamharibo.goms.domain.outing.service.impl

import com.teamharibo.goms.domain.common.enums.Action
import com.teamharibo.goms.domain.common.enums.Status
import com.teamharibo.goms.domain.late.entity.Late
import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.outing.dto.request.QrToggleRequest
import com.teamharibo.goms.domain.outing.entity.Outing
import com.teamharibo.goms.domain.outing.exception.NotOutingException
import com.teamharibo.goms.domain.outing.exception.QrExpiredException
import com.teamharibo.goms.domain.outing.repository.OutingRepository
import com.teamharibo.goms.fixture.MemberFixture
import com.teamharibo.goms.fixture.OutingFixture
import com.teamharibo.goms.global.config.OutingTimeProperties
import com.teamharibo.goms.global.util.MemberUtil
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class QrComingServiceImplTest : DescribeSpec({

    val zone = ZoneId.of("Asia/Seoul")
    val memberUtil = mockk<MemberUtil>()
    val outingRepository = mockk<OutingRepository>()
    val lateRepository = mockk<LateRepository>()
    val properties = OutingTimeProperties(
        firstAdmissionYear = 2017,
        schoolYearStartMonth = 3,
        schoolYearStartDay = 1,
        startTimes = mapOf(
            1 to LocalTime.of(18, 50),
            2 to LocalTime.of(18, 45),
            3 to LocalTime.of(18, 40)
        ),
        endTime = LocalTime.of(19, 25),
        allowedDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
    )
    val outingAt = LocalDateTime.of(2026, 12, 14, 18, 50)

    fun serviceAt(dateTime: LocalDateTime) = QrComingServiceImpl(
        memberUtil,
        outingRepository,
        lateRepository,
        properties,
        Clock.fixed(dateTime.atZone(zone).toInstant(), zone)
    )

    fun request() = QrToggleRequest(uuid = "uuid-1", exp = OutingFixture.futureExpMs())

    beforeEach { clearMocks(memberUtil, outingRepository, lateRepository) }

    describe("QrComingService") {

        context("Given: OUTING 상태 멤버 + 유효 QR + 18:50 외출") {

            listOf(
                LocalDateTime.of(2026, 12, 14, 19, 10),
                LocalDateTime.of(2026, 12, 14, 19, 25, 0),
                LocalDateTime.of(2026, 12, 14, 19, 25, 0, 999_000_000)
            ).forEach { comingAt ->
                it("When: ${comingAt.toLocalTime()}에 귀교 QR 스캔 시 Then: 지각 없이 COMING으로 복귀한다") {
                    val member = MemberFixture.outing()
                    val activeOuting = Outing(member = member, outingAt = outingAt).also { it.id = 1L }
                    every { memberUtil.currentMemberForUpdate() } returns member
                    every { outingRepository.findTopByMemberIdAndComingAtIsNullOrderByIdDesc(member.id!!) } returns activeOuting

                    val response = serviceAt(comingAt).coming(request())

                    response.action shouldBe Action.IN
                    response.status shouldBe Status.COMING
                    response.outingId shouldBe activeOuting.id!!
                    response.lateCreated shouldBe false
                    response.lateId shouldBe null
                    activeOuting.comingAt shouldBe comingAt
                    member.status shouldBe Status.COMING
                    verify(exactly = 0) { lateRepository.save(any()) }
                }
            }

            it("When: 19:25:01에 귀교 QR 스캔 시 Then: 지각이 생성되고 CANNOT_OUTING이 된다") {
                val member = MemberFixture.outing()
                val activeOuting = Outing(member = member, outingAt = outingAt).also { it.id = 1L }
                val comingAt = LocalDateTime.of(2026, 12, 14, 19, 25, 1)
                val savedLate = slot<Late>()
                every { memberUtil.currentMemberForUpdate() } returns member
                every { outingRepository.findTopByMemberIdAndComingAtIsNullOrderByIdDesc(member.id!!) } returns activeOuting
                every { lateRepository.countByMemberId(member.id!!) } returns 2L
                every { lateRepository.save(capture(savedLate)) } answers { savedLate.captured.also { it.id = 10L } }

                val response = serviceAt(comingAt).coming(request())

                response.action shouldBe Action.IN
                response.status shouldBe Status.CANNOT_OUTING
                response.lateCreated shouldBe true
                response.lateId shouldBe 10L
                activeOuting.comingAt shouldBe comingAt
                member.status shouldBe Status.CANNOT_OUTING
                savedLate.captured.outing shouldBe activeOuting
                savedLate.captured.comingAt shouldBe comingAt
                savedLate.captured.lateCount shouldBe 3L
            }
        }

        context("Given: 활성 Outing 없음") {
            it("When: 귀교 QR 스캔 시 Then: NotOutingException이 발생한다") {
                val member = MemberFixture.student()
                every { memberUtil.currentMemberForUpdate() } returns member
                every { outingRepository.findTopByMemberIdAndComingAtIsNullOrderByIdDesc(any()) } returns null

                shouldThrow<NotOutingException> {
                    serviceAt(LocalDateTime.of(2026, 12, 14, 19, 10)).coming(request())
                }
            }
        }

        context("Given: 만료된 QR exp") {
            it("When: 귀교 QR 스캔 시 Then: QrExpiredException이 발생한다") {
                shouldThrow<QrExpiredException> {
                    serviceAt(LocalDateTime.of(2026, 12, 14, 19, 10))
                        .coming(QrToggleRequest(uuid = "uuid-1", exp = OutingFixture.pastExpMs()))
                }
            }
        }
    }
})
