package com.teamharibo.goms.domain.late.dto.response

import com.teamharibo.goms.domain.common.enums.Department
import java.time.LocalDate
import java.time.LocalDateTime

data class InternalLateListResponse(
    val date: LocalDate,
    val students: List<InternalLateStudentResponse>
)

data class InternalLateStudentResponse(
    val name: String,
    val grade: Int,
    val department: Department,
    val lateCount: Long,
    val comingAt: LocalDateTime
)
