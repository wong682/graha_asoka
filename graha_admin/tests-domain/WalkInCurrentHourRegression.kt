import com.example.core.domain.BusinessRules
import java.time.Instant
fun main() {
    fun ms(s: String) = Instant.parse(s).toEpochMilli()
    val now = ms("2026-12-27T07:30:00Z") // 14:30 WIB
    check(!BusinessRules.isWalkInStartAllowed(ms("2026-12-27T06:00:00Z"), now))
    check(BusinessRules.isWalkInStartAllowed(ms("2026-12-27T07:00:00Z"), now))
    check(BusinessRules.isWalkInStartAllowed(ms("2026-12-27T08:00:00Z"), now))
    check(!BusinessRules.isWalkInStartAllowed(ms("2026-12-27T07:30:00Z"), now))
    check(!BusinessRules.isWalkInStartAllowed(ms("2026-12-27T07:00:00Z"), ms("2026-12-27T08:00:00Z")))
    check(BusinessRules.isWalkInStartAllowed(ms("2026-12-28T01:00:00Z"), now))
    check(!BusinessRules.isWalkInStartAllowed(ms("2026-12-26T08:00:00Z"), now))
    check(BusinessRules.isWalkInStartAllowed(ms("2027-01-16T01:00:00Z"), now))
    check(!BusinessRules.isWalkInStartAllowed(ms("2027-01-17T01:00:00Z"), now))
    check(!BusinessRules.isWalkInStartAllowed(ms("2026-12-27T16:00:00Z"), ms("2026-12-27T17:00:00Z")))
    println("PASS: 10 walk-in time boundaries")
}
