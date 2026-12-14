
package com.boran.jarvis

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object OpenRouterClient {

    fun ask(
        apiKey: String,
        model: String,
        screen: String,
        command: String
    ): String {

        require(apiKey.isNotBlank()) {
            "OpenRouter API anahtarı boş."
        }

        require(model.isNotBlank()) {
            "Model adı boş."
        }

        val systemPrompt = """
You are Boran Jarvis, a Turkish Android accessibility assistant.

You receive the user's command and the current visible Android accessibility text.

Return ONLY valid JSON. No markdown.

Required format:
{
  "reply": "Turkish explanation",
  "actions": [
    {"type":"open_app","package":"ru.zdevs.zarchiver"},
    {"type":"click","text":"Downloads"},
    {"type":"scroll","direction":"down"},
    {"type":"back"},
    {"type":"wait","ms":1000},
    {"type":"type","text":"example"}
  ]
}

Rules:
- Use only the listed action types.
- Never invent screen buttons.
- Use exact visible text when possible.
- If the requested app is ZArchiver, use package
  ru.zdevs.zarchiver.
- If the screen does not contain enough information,
  explain that in reply and return an empty actions array.
- Never perform deletion, uninstalling, sending,
  purchasing, sharing, or other destructive actions.
- Never try to bypass permissions, passwords,
  security prompts or Android restrictions.
- Do not use coordinates.
- Keep the action list short and sequential.
- The app will ask the user for approval before execution.
""".trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })

            put(JSONObject().apply {
                put("role", "user")
                put(
                    "content",
                    """
                    CURRENT SCREEN:
                    $screen

                    USER COMMAND:
                    $command
                    """.trimIndent()
                )
            })
        }

        val body = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.1)
            put("max_tokens", 1200)
        }

        val connection =
            URL("https://openrouter.ai/api/v1/chat/completions")
                .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.doOutput = true

            connection.setRequestProperty(
                "Authorization",
                "Bearer $apiKey"
            )

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.setRequestProperty(
                "HTTP-Referer",
                "https://github.com/boranjarvis"
            )

            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream.bufferedReader().use {
                it.readText()
            }

            if (status !in 200..299) {
                throw Exception(
                    "OpenRouter HTTP $status: $response"
                )
            }

            val json = JSONObject(response)

            val content = json
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")

            return content
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

        } finally {
            connection.disconnect()
        }
    }
}
