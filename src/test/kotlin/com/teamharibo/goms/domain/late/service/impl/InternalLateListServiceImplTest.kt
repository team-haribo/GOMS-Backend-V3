package com.teamharibo.goms.domain.late.service.impl

import com.teamharibo.goms.domain.common.enums.Department
import com.teamharibo.goms.domain.common.enums.Gender
import com.teamharibo.goms.domain.common.enums.Role
import com.teamharibo.goms.domain.late.entity.Late
import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.member.entity.Member
import com.teamharibo.goms.domain.outing.entity.Outing
import com.teamharibo.goms.domain.studentcouncil.exception.InvalidInternalSecretException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class InternalLateListServiceImplTest : DescribeSpec({

    val zone = ZoneId.of("Asia/Seoul")
    val lateRepository = mockk<LateRepository>()
    val clock = Clock.fixed(LocalDateTime.of(2026, 12, 16, 19, 26).atZone(zone).toInstant(), zone)
    val service = InternalLateListServiceImpl(lateRepository, clock, "secret")

    fun late(name: String, grade: Int, department: Department, lateCount: Long): Late {
        val member = Member(
            email = "$name@gsm.hs.kr",
            password = "encoded_password",
            name = name,
            grade = grade,
            department = department,
            gender = Gender.MALE,
            role = Role.ROLE_STUDENT
        )
        val comingAt = LocalDateTime.of(2026, 12, 16, 19, 25, 1)
        return Late(
            member = member,
            outing = Outing(member = member, outingAt = LocalDateTime.of(2026, 12, 16, 18, 50)),
            comingAt = comingAt,
            lateCount = lateCount
        )
    }

    beforeEach { clearMocks(lateRepository) }

    describe("InternalLateListService.list()") {

        context("Given: 올바른 secret, date 생략") {
            it("When: 조회 시 Then: Asia/Seoul 오늘 범위로 조회하고 기수·학과·이름 순으로 반환한다") {
                every {
                    lateRepository.findAllByComingAtRangeWithMember(
                        LocalDateTime.of(2026, 12, 16, 0, 0),
                        LocalDateTime.of(2026, 12, 17, 0, 0)
                    )
                } returns listOf(
                    late("이영희", 10, Department.SW, 1L),
                    late("박민수", 9, Department.IOT, 2L),
                    late("김철수", 10, Department.SW, 1L)
                )

                val response = service.list("secret", null)

                response.date shouldBe LocalDate.of(2026, 12, 16)
                response.students.map { it.name } shouldBe listOf("박민수", "김철수", "이영희")
                val first = response.students.first()
                first.grade shouldBe 9
                first.department shouldBe Department.IOT
                first.lateCount shouldBe 2L
                first.comingAt shouldBe LocalDateTime.of(2026, 12, 16, 19, 25, 1)
            }
        }

        context("Given: 올바른 secret, date 지정") {
            it("When: 조회 시 Then: 지정한 날짜 범위로 조회한다") {
                every { lateRepository.findAllByComingAtRangeWithMember(any(), any()) } returns emptyList()

                val response = service.list("secret", LocalDate.of(2026, 12, 14))

                response.date shouldBe LocalDate.of(2026, 12, 14)
                response.students shouldBe emptyList()
                verify(exactly = 1) {
                    lateRepository.findAllByComingAtRangeWithMember(
                        LocalDateTime.of(2026, 12, 14, 0, 0),
                        LocalDateTime.of(2026, 12, 15, 0, 0)
                    )
                }
            }
        }

        context("Given: secret 불일치") {
            listOf("wrong", null).forEach { secret ->
                it("When: secret=$secret 으로 조회 시 Then: InvalidInternalSecretException이 발생하고 조회하지 않는다") {
                    shouldThrow<InvalidInternalSecretException> { service.list(secret, null) }
                    verify(exactly = 0) { lateRepository.findAllByComingAtRangeWithMember(any(), any()) }
                }
            }
        }
    }
})
