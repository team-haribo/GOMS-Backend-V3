package com.teamharibo.goms.domain.late.event

import com.teamharibo.goms.global.discord.DiscordEmbed
import com.teamharibo.goms.global.discord.DiscordField
import com.teamharibo.goms.global.discord.DiscordWebhookService
import com.teamharibo.goms.global.log.LogFormat
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 지각 자동 처리 트랜잭션이 커밋된 뒤 지각자 목록을 Discord embed로 보낸다.
 * 알림 실패는 지각 처리 결과에 영향을 주지 않도록 warn 로그만 남긴다.
 */
@Component
class LateCreatedDiscordNotifier(
    private val discordWebhookService: DiscordWebhookService
) {

    private val log = LoggerFactory.getLogger(LateCreatedDiscordNotifier::class.java)

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun notify(event: LateCreatedEvent) {
        try {
            discordWebhookService.send(createEmbed(event))
        } catch (e: Exception) {
            log.warn(
                LogFormat.message(
                    domain = "LATE",
                    event = "지각 Discord 알림 실패",
                    "lateCount" to event.students.size,
                    "exception" to e.javaClass.simpleName
                )
            )
        }
    }

    fun createEmbed(event: LateCreatedEvent): DiscordEmbed {
        val lines = event.students
            .sortedWith(compareBy({ it.grade }, { it.department }, { it.name }))
            .map { "• ${it.grade}기 ${it.department} ${it.name} · 누적 ${it.lateCount}회" }

        return DiscordEmbed(
            title = "⏰ 지각 처리",
            description = truncate(lines),
            color = LATE_COLOR,
            fields = listOf(
                DiscordField(name = "환경", value = discordWebhookService.deployEnv(), inline = true),
                DiscordField(name = "인원", value = "${event.students.size}명", inline = true),
                DiscordField(name = "처리 시각", value = event.processedAt.format(PROCESSED_AT_FORMATTER), inline = false)
            )
        )
    }

    /**
     * Discord embed description 한도(4096자)를 넘지 않도록 넘치는 학생은 "외 N명"으로 줄인다.
     */
    private fun truncate(lines: List<String>): String {
        val shown = mutableListOf<String>()
        var length = 0
        for (line in lines) {
            if (length + line.length + 1 > DESCRIPTION_LIMIT) break
            shown += line
            length += line.length + 1
        }
        val rest = lines.size - shown.size
        return if (rest == 0) shown.joinToString("\n") else shown.joinToString("\n") + "\n외 ${rest}명"
    }

    companion object {
        private const val LATE_COLOR = 15105570
        private const val DESCRIPTION_LIMIT = 4000
        private val PROCESSED_AT_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy년 MM월 dd일 a hh시 mm분 ss초", Locale.KOREAN)
    }
}
