val lazyTopLevel = Any()

class WithCompanion {
    companion object {
        val value = Any()
    }
}

value class ValueWithCompanion(val raw: Int) {
    companion object {
        val ZERO = ValueWithCompanion(0)
    }
}

fun normalEarlyReturn(flag: Boolean) {
    if (flag) return
    println("not returned")
}

fun main() {
    println(lazyTopLevel)
    println(WithCompanion.value)
    println(ValueWithCompanion.ZERO)
    normalEarlyReturn(true)
}
