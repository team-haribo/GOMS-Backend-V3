package com.teamharibo.goms.domain.late.event

import com.teamharibo.goms.domain.common.enums.Department
import com.teamharibo.goms.global.discord.DiscordEmbed
import com.teamharibo.goms.global.discord.DiscordWebhookService
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.time.LocalDateTime

class LateCreatedDiscordNotifierTest : DescribeSpec({

    val processedAt = LocalDateTime.of(2026, 12, 16, 19, 25, 1)

    fun student(name: String, grade: Int, department: Department = Department.SW, lateCount: Long = 1L) =
        LateCreatedEvent.LateStudent(name = name, grade = grade, department = department, lateCount = lateCount)

    describe("LateCreatedDiscordNotifier") {

        context("Given: 지각자 3명") {
            val webhookService = mockk<DiscordWebhookService>()
            val notifier = LateCreatedDiscordNotifier(webhookService)
            val embedSlot = slot<DiscordEmbed>()
            every { webhookService.deployEnv() } returns "prod"
            every { webhookService.send(capture(embedSlot)) } returns Unit

            it("When: 이벤트 수신 시 Then: 기수·학과·이름 순으로 정렬한 embed를 보낸다") {
                notifier.notify(
                    LateCreatedEvent(
                        processedAt = processedAt,
                        students = listOf(
                            student("이승준", 10),
                            student("김민욱", 9, Department.IOT, 2L),
                            student("김성찬", 10)
                        )
                    )
                )

                val embed = embedSlot.captured
                embed.title shouldBe "⏰ 지각 처리"
                embed.description shouldBe listOf(
                    "• 9기 IOT 김민욱 · 누적 2회",
                    "• 10기 SW 김성찬 · 누적 1회",
                    "• 10기 SW 이승준 · 누적 1회"
                ).joinToString("\n")
                embed.fields.map { it.name to it.value } shouldBe listOf(
                    "환경" to "prod",
                    "인원" to "3명",
                    "처리 시각" to "2026년 12월 16일 오후 07시 25분 01초"
                )
            }
        }

        context("Given: description 한도를 넘는 지각자 수") {
            val webhookService = mockk<DiscordWebhookService>()
            val notifier = LateCreatedDiscordNotifier(webhookService)
            every { webhookService.deployEnv() } returns "prod"

            it("When: embed 생성 시 Then: 4000자 이하로 자르고 남은 인원을 표시한다") {
                val students = (1..300).map { student("학생$it", 10) }
                val embed = notifier.createEmbed(LateCreatedEvent(processedAt, students))

                (embed.description.length <= 4096) shouldBe true
                embed.description shouldEndWith "명"
                embed.fields.single { it.name == "인원" }.value shouldBe "300명"
            }
        }

        context("Given: Discord 전송 실패") {
            val webhookService = mockk<DiscordWebhookService>()
            val notifier = LateCreatedDiscordNotifier(webhookService)
            every { webhookService.deployEnv() } returns "prod"
            every { webhookService.send(any()) } throws IllegalStateException("timeout")

            it("When: 이벤트 수신 시 Then: 예외를 밖으로 던지지 않는다") {
                shouldNotThrowAny {
                    notifier.notify(LateCreatedEvent(processedAt, listOf(student("이승준", 10))))
                }
                verify(exactly = 1) { webhookService.send(any()) }
            }
        }
    }
})
