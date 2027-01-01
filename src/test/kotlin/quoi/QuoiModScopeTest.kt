package quoi

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import kotlin.test.assertTrue

@Timeout(5)
class QuoiModScopeTest {
    @Test
    fun `a failed job does not end the shared scope`() = runBlocking {
        QuoiMod.scope.launch(CoroutineExceptionHandler { _, _ -> }) { error("expected") }.join()

        var ran = false
        QuoiMod.scope.launch { ran = true }.join()
        assertTrue(ran)
    }
}
