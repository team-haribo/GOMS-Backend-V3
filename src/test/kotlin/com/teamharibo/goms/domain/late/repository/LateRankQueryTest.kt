package com.teamharibo.goms.domain.late.repository

import com.teamharibo.goms.domain.common.enums.Department
import com.teamharibo.goms.domain.common.enums.Gender
import com.teamharibo.goms.domain.common.enums.Role
import com.teamharibo.goms.domain.late.entity.Late
import com.teamharibo.goms.domain.member.entity.Member
import com.teamharibo.goms.domain.outing.entity.Outing
import io.kotest.matchers.shouldBe
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.data.domain.PageRequest
import org.springframework.test.context.TestPropertySource
import java.time.LocalDateTime

/**
 * 지각 랭킹은 학생당 한 줄이고 지각 횟수 내림차순이다.
 * 횟수가 같으면 가장 최근에 지각한 학생이 먼저 오고, 지각 시각까지 같으면 기수·학과·이름 순이다.
 */
@DataJpaTest
@TestPropertySource(properties = ["spring.profiles.active="])
class LateRankQueryTest @Autowired constructor(
    private val lateRepository: LateRepository,
    private val entityManager: EntityManager
) {

    private var sequence = 0

    @Test
    fun `여러 번 지각한 학생도 한 번만 나오고 지각 횟수와 최근 지각 시각을 반환한다`() {
        val member = saveMember("가학생", grade = 1)
        saveLate(member, lateCount = 1, comingAt = at(7))
        saveLate(member, lateCount = 2, comingAt = at(9))
        saveLate(member, lateCount = 3, comingAt = at(14))
        clearPersistenceContext()

        val rank = lateRepository.findMemberLateRank(PageRequest.of(0, 5))

        rank.size shouldBe 1
        rank[0].memberId shouldBe member.id
        rank[0].lateCount shouldBe 3L
        rank[0].lastComingAt shouldBe at(14)
    }

    @Test
    fun `지각 횟수가 같으면 최근에 지각한 학생이 먼저 온다`() {
        val older = saveMember("가학생", grade = 1)
        saveLate(older, lateCount = 1, comingAt = at(7))
        saveLate(older, lateCount = 2, comingAt = at(14))
        val newer = saveMember("나학생", grade = 3)
        saveLate(newer, lateCount = 1, comingAt = at(9))
        saveLate(newer, lateCount = 2, comingAt = at(16))
        val most = saveMember("다학생", grade = 2)
        saveLate(most, lateCount = 1, comingAt = at(2))
        saveLate(most, lateCount = 2, comingAt = at(7))
        saveLate(most, lateCount = 3, comingAt = at(9))
        clearPersistenceContext()

        val ids = lateRepository.findMemberLateRank(PageRequest.of(0, 5)).map { it.memberId }

        ids shouldBe listOf(most.id, newer.id, older.id)
    }

    @Test
    fun `지각 횟수와 최근 지각 시각이 같으면 기수 순서를 따른다`() {
        val third = saveMember("가학생", grade = 3)
        saveLate(third, lateCount = 1, comingAt = at(16))
        val first = saveMember("나학생", grade = 1)
        saveLate(first, lateCount = 1, comingAt = at(16))
        clearPersistenceContext()

        val ids = lateRepository.findMemberLateRank(PageRequest.of(0, 5)).map { it.memberId }

        ids shouldBe listOf(first.id, third.id)
    }

    @Test
    fun `페이지 크기만큼 학생 수를 자른다`() {
        repeat(7) { saveLate(saveMember("학생$it", grade = 1), lateCount = 1, comingAt = at(it + 1)) }
        clearPersistenceContext()

        val rank = lateRepository.findMemberLateRank(PageRequest.of(0, 5))

        rank.size shouldBe 5
        rank[0].lastComingAt shouldBe at(7)
    }

    private fun at(day: Int): LocalDateTime = LocalDateTime.of(2026, 12, day, 19, 25, 1)

    private fun saveMember(name: String, grade: Int): Member {
        val member = Member(
            email = "late-rank-${++sequence}@gsm.hs.kr",
            password = "encoded_password",
            name = name,
            grade = grade,
            department = Department.SW,
            gender = Gender.MALE,
            role = Role.ROLE_STUDENT
        )
        entityManager.persist(member)
        return member
    }

    private fun saveLate(member: Member, lateCount: Long, comingAt: LocalDateTime): Late {
        val outing = Outing(member = member, outingAt = comingAt.minusMinutes(40), comingAt = comingAt)
        entityManager.persist(outing)
        val late = Late(member = member, outing = outing, comingAt = comingAt, lateCount = lateCount)
        entityManager.persist(late)
        return late
    }

    private fun clearPersistenceContext() {
        entityManager.flush()
        entityManager.clear()
    }
}
