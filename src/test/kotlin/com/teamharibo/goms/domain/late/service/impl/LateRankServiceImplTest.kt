package com.teamharibo.goms.domain.late.service.impl

import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.late.repository.MemberLateRank
import com.teamharibo.goms.domain.member.repository.MemberRepository
import com.teamharibo.goms.fixture.MemberFixture
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.data.domain.Pageable
import java.time.LocalDateTime

class LateRankServiceImplTest : DescribeSpec({

    val lateRepository = mockk<LateRepository>()
    val memberRepository = mockk<MemberRepository>()
    val service = LateRankServiceImpl(lateRepository, memberRepository)

    beforeEach { clearMocks(lateRepository, memberRepository) }

    fun rank(memberId: Long, lateCount: Long, lastComingAt: LocalDateTime) = object : MemberLateRank {
        override val memberId = memberId
        override val lateCount = lateCount
        override val lastComingAt = lastComingAt
    }

    describe("LateRankService") {

        context("Given: Top5 데이터 있음") {
            val member1 = MemberFixture.student(id = 1L)
            val member2 = MemberFixture.student(id = 2L).also { it.name = "김철수" }
            val latest1 = LocalDateTime.of(2026, 12, 16, 19, 25, 1)
            val latest2 = LocalDateTime.of(2026, 12, 14, 19, 25, 1)

            it("When: Top5 조회 시 Then: 랭킹 순서대로 학생 DTO와 최근 지각 시각을 반환한다") {
                every { lateRepository.findMemberLateRank(any<Pageable>()) } returns listOf(
                    rank(member2.id!!, 3L, latest2),
                    rank(member1.id!!, 2L, latest1)
                )
                every { memberRepository.findAllById(listOf(2L, 1L)) } returns listOf(member1, member2)

                val response = service.getTop5()

                response.students.size shouldBe 2
                response.students[0].memberId shouldBe member2.id!!
                response.students[0].name shouldBe member2.name
                response.students[0].comingAt shouldBe latest2
                response.students[1].memberId shouldBe member1.id!!
                response.students[1].role shouldBe member1.role
                response.students[1].status shouldBe member1.status
                response.students[1].comingAt shouldBe latest1
            }
        }

        context("Given: 데이터 없음") {
            it("When: Top5 조회 시 Then: 회원 조회 없이 빈 리스트를 반환한다") {
                every { lateRepository.findMemberLateRank(any<Pageable>()) } returns emptyList()

                val response = service.getTop5()

                response.students.shouldBeEmpty()
                verify(exactly = 0) { memberRepository.findAllById(any<List<Long>>()) }
            }
        }
    }
})
