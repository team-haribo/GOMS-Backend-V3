package com.teamharibo.goms.domain.late.service.impl

import com.teamharibo.goms.domain.late.dto.response.LateRankListResponse
import com.teamharibo.goms.domain.late.repository.LateRepository
import com.teamharibo.goms.domain.late.service.LateRankService
import com.teamharibo.goms.domain.member.repository.MemberRepository
import com.teamharibo.goms.domain.studentcouncil.dto.response.LateStudentResponse
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class LateRankServiceImpl(
    private val lateRepository: LateRepository,
    private val memberRepository: MemberRepository
) : LateRankService {

    override fun getTop5(): LateRankListResponse {
        val top5 = lateRepository.findMemberLateRank(PageRequest.of(0, 5))
        if (top5.isEmpty()) {
            return LateRankListResponse(students = emptyList())
        }

        val membersById = memberRepository.findAllById(top5.map { it.memberId })
            .associateBy { it.id!! }

        return LateRankListResponse(
            students = top5.mapNotNull { rank ->
                val member = membersById[rank.memberId] ?: return@mapNotNull null
                LateStudentResponse(
                    memberId = member.id!!,
                    name = member.name,
                    grade = member.grade,
                    department = member.department,
                    role = member.role,
                    status = member.status,
                    profileImageUrl = member.profileImageUrl,
                    comingAt = rank.lastComingAt
                )
            }
        )
    }
}
