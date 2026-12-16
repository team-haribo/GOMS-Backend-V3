package com.teamharibo.goms.domain.late.controller

import com.teamharibo.goms.domain.common.enums.Department
import com.teamharibo.goms.domain.late.dto.response.InternalLateListResponse
import com.teamharibo.goms.domain.late.dto.response.InternalLateStudentResponse
import com.teamharibo.goms.domain.late.service.InternalLateListService
import com.teamharibo.goms.domain.studentcouncil.exception.InvalidInternalSecretException
import com.teamharibo.goms.global.exception.GlobalExceptionHandler
import io.kotest.core.spec.style.DescribeSpec
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonMapperBuilder
import java.time.LocalDate
import java.time.LocalDateTime

class InternalLateControllerTest : DescribeSpec({

    val service = mockk<InternalLateListService>()
    val objectMapper: JsonMapper = jacksonMapperBuilder().build()
    val mockMvc = MockMvcBuilders
        .standaloneSetup(InternalLateController(service))
        .setControllerAdvice(GlobalExceptionHandler())
        .setMessageConverters(JacksonJsonHttpMessageConverter(objectMapper))
        .build()

    val url = "/api/v3/internal/late"

    beforeEach { clearMocks(service) }

    describe("GET $url") {

        context("정상 요청") {
            it("200 OK 와 날짜·지각자 목록을 반환하고, 헤더와 date를 Service로 전달한다") {
                every { service.list("secret", LocalDate.of(2026, 12, 16)) } returns InternalLateListResponse(
                    date = LocalDate.of(2026, 12, 16),
                    students = listOf(
                        InternalLateStudentResponse(
                            name = "김철수",
                            grade = 10,
                            department = Department.SW,
                            lateCount = 1L,
                            comingAt = LocalDateTime.of(2026, 12, 16, 19, 25, 1)
                        )
                    )
                )

                mockMvc.perform(get(url).header("X-Internal-Secret", "secret").param("date", "2026-12-16"))
                    .andExpect(status().isOk)
                    .andExpect(jsonPath("$.date").value("2026-12-16"))
                    .andExpect(jsonPath("$.students[0].name").value("김철수"))
                    .andExpect(jsonPath("$.students[0].grade").value(10))
                    .andExpect(jsonPath("$.students[0].department").value("SW"))
                    .andExpect(jsonPath("$.students[0].lateCount").value(1))

                verify(exactly = 1) { service.list("secret", LocalDate.of(2026, 12, 16)) }
            }

            it("date를 생략하면 null을 Service로 전달한다") {
                every { service.list("secret", null) } returns InternalLateListResponse(
                    date = LocalDate.of(2026, 12, 16),
                    students = emptyList()
                )

                mockMvc.perform(get(url).header("X-Internal-Secret", "secret"))
                    .andExpect(status().isOk)
                    .andExpect(jsonPath("$.students").isEmpty)

                verify(exactly = 1) { service.list("secret", null) }
            }
        }

        context("secret 불일치") {
            it("Service가 InvalidInternalSecretException을 던지면 403 과 전역 ErrorResponse를 반환한다") {
                every { service.list("wrong", null) } throws InvalidInternalSecretException()

                mockMvc.perform(get(url).header("X-Internal-Secret", "wrong"))
                    .andExpect(status().isForbidden)
                    .andExpect(jsonPath("$.status").value(403))
            }
        }
    }
})
