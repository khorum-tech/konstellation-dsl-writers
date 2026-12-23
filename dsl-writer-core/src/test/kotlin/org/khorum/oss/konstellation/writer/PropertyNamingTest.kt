package org.khorum.oss.konstellation.writer

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals

class PropertyNamingTest {

    @ParameterizedTest
    @CsvSource(
        "runsOn, runs-on, runs_on, RUNS_ON",
        "timeoutMinutes, timeout-minutes, timeout_minutes, TIMEOUT_MINUTES",
        "name, name, name, NAME",
        "httpURLPath, http-url-path, http_url_path, HTTP_URL_PATH",
        "URLPath, url-path, url_path, URL_PATH",
        "v2Api, v2-api, v2_api, V2_API",
        "already_snake, already-snake, already_snake, ALREADY_SNAKE",
        "kebab-case, kebab-case, kebab_case, KEBAB_CASE",
        "ID, id, id, ID",
    )
    fun `splits camel case into words`(name: String, kebab: String, snake: String, screaming: String) {
        assertEquals(kebab, PropertyNaming.KEBAB_CASE.keyFor(name))
        assertEquals(snake, PropertyNaming.SNAKE_CASE.keyFor(name))
        assertEquals(screaming, PropertyNaming.SCREAMING_SNAKE_CASE.keyFor(name))
    }

    @Test
    fun `as is keeps the name`() {
        assertEquals("httpURLPath", PropertyNaming.AS_IS.keyFor("httpURLPath"))
    }
}
