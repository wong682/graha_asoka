import com.example.core.domain.BusinessRules
fun main() {
 check(!BusinessRules.wouldExceedCustomerLimit(listOf(8L to 10L,9L to 11L,10L to 12L),8,12))
 check(BusinessRules.wouldExceedCustomerLimit(List(3){8L to 10L},9,11))
 check(!BusinessRules.wouldExceedCustomerLimit(List(3){8L to 10L},10,11))
 check(!BusinessRules.isEventPubliclyVisible(true,null,null,20,10))
 check(BusinessRules.isEventPubliclyVisible(true,null,10,20,10))
 check(!BusinessRules.isEventPubliclyVisible(true,null,10,20,20))
 println("6 Kotlin assertions passed")
}
