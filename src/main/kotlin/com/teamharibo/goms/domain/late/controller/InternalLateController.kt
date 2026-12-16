package com.teamharibo.goms.domain.late.controller

import com.teamharibo.goms.domain.late.dto.response.InternalLateListResponse
import com.teamharibo.goms.domain.late.service.InternalLateListService
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

/**
 * Discord 봇이 지각 처리 직후 당일 지각자 목록을 조회하는 내부 API.
 * JWT 대신 X-Internal-Secret으로 호출자를 확인한다.
 */
@RestController
@RequestMapping("/api/v3/internal/late")
class InternalLateController(
    private val internalLateListService: InternalLateListService
) {

    @GetMapping
    fun list(
        @RequestHeader("X-Internal-Secret") internalSecret: String,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate?
    ): ResponseEntity<InternalLateListResponse> {
        return ResponseEntity.ok(internalLateListService.list(internalSecret, date))
    }
}
