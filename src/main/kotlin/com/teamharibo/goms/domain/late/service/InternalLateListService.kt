package com.teamharibo.goms.domain.late.service

import com.teamharibo.goms.domain.late.dto.response.InternalLateListResponse
import java.time.LocalDate

interface InternalLateListService {
    fun list(internalSecret: String?, date: LocalDate?): InternalLateListResponse
}
