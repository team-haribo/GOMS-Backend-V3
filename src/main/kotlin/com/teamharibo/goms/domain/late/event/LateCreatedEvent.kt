package com.teamharibo.goms.domain.late.event

import com.teamharibo.goms.domain.common.enums.Department
import java.time.LocalDateTime

/**
 * 미복귀 지각 자동 처리로 지각이 1건 이상 생성되었음을 알리는 이벤트.
 * 트랜잭션 커밋 뒤에 소비되므로 Lazy Entity 대신 알림에 필요한 값만 담는다.
 */
data class LateCreatedEvent(
    val processedAt: LocalDateTime,
    val students: List<LateStudent>
) {
    data class LateStudent(
        val name: String,
        val grade: Int,
        val department: Department,
        val lateCount: Long
    )
}
