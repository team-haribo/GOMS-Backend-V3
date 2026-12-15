package com.teamharibo.goms.domain.late.job

import com.teamharibo.goms.domain.common.enums.Status
import com.teamharibo.goms.domain.late.entity.Late
import com.teamharibo.goms.domain.late.event.LateCreatedEvent
import com.teamharibo.goms.domain.late.repository.MemberLateCount
import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.member.repository.MemberRepository
import com.teamharibo.goms.domain.outing.repository.OutingRepository
import com.teamharibo.goms.fixture.MemberFixture
import com.teamharibo.goms.fixture.OutingFixture
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.springframework.context.ApplicationEventPublisher

class LateAutoCreateJobTest : DescribeSpec({

    describe("LateAutoCreateJob") {

        context("Given: OUTING 상태 활성 외출자가 존재한다") {
            val member = MemberFixture.outing(id = 1L)
            val outing = OutingFixture.active(member)
            val lateSlot = slot<Iterable<Late>>()
            val outingRepository = mockk<OutingRepository>()
            val lateRepository = mockk<LateRepository>()
            val memberRepository = mockk<MemberRepository>()
            val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
            val job = LateAutoCreateJob(outingRepository, lateRepository, memberRepository, eventPublisher)
            val eventSlot = slot<LateCreatedEvent>()
            val memberLateCount = mockk<MemberLateCount>()

            every { outingRepository.findAllActiveMemberIds() } returns listOf(member.id!!)
            every { memberRepository.findAllByIdForUpdate(listOf(member.id!!)) } returns listOf(member)
            every { outingRepository.findAllActiveByMemberIdInForUpdate(listOf(member.id!!)) } returns listOf(outing)
            every { lateRepository.findAllOutingIdsIn(listOf(outing.id!!)) } returns emptyList()
            every { lateRepository.countByMemberIds(listOf(member.id!!)) } returns listOf(memberLateCount)
            every { memberLateCount.memberId } returns member.id!!
            every { memberLateCount.lateCount } returns 2L
            every { lateRepository.saveAll(capture(lateSlot)) } answers { firstArg<Iterable<Late>>().toList() }

            it("When: 자동 지각 생성 시 Then: Late를 저장하고 외출을 복귀 처리한 뒤 외출금지 상태로 변경한다") {
                job.createLatesForOutingMembers()

                val late = lateSlot.captured.single()
                late.member shouldBe member
                late.outing shouldBe outing
                late.lateCount shouldBe 3L
                late.comingAt shouldNotBe null
                outing.comingAt shouldNotBe null
                member.status shouldBe Status.CANNOT_OUTING
            }

            it("When: 자동 지각 생성 시 Then: 지각자 정보를 담은 LateCreatedEvent를 발행한다") {
                verify { eventPublisher.publishEvent(capture(eventSlot)) }
                val student = eventSlot.captured.students.single()
                student.name shouldBe member.name
                student.grade shouldBe member.grade
                student.department shouldBe member.department
                student.lateCount shouldBe 3L
            }
        }

        context("Given: 이미 같은 외출 건으로 지각이 생성되었다") {
            val member = MemberFixture.outing(id = 2L)
            val outing = OutingFixture.active(member)
            val outingRepository = mockk<OutingRepository>()
            val lateRepository = mockk<LateRepository>()
            val memberRepository = mockk<MemberRepository>()
            val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
            val job = LateAutoCreateJob(outingRepository, lateRepository, memberRepository, eventPublisher)

            every { outingRepository.findAllActiveMemberIds() } returns listOf(member.id!!)
            every { memberRepository.findAllByIdForUpdate(listOf(member.id!!)) } returns listOf(member)
            every { outingRepository.findAllActiveByMemberIdInForUpdate(listOf(member.id!!)) } returns listOf(outing)
            every { lateRepository.findAllOutingIdsIn(listOf(outing.id!!)) } returns listOf(outing.id!!)
            every { lateRepository.saveAll(emptyList<Late>()) } returns emptyList()

            it("When: 자동 지각 생성 시 Then: 중복 저장하지 않고 상태를 변경하지 않는다") {
                job.createLatesForOutingMembers()

                member.status shouldBe Status.OUTING
                outing.comingAt shouldBe null
                verify(exactly = 0) { lateRepository.countByMemberId(any()) }
                verify(exactly = 0) { lateRepository.countByMemberIds(any()) }
                verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
            }
        }
    }
})
