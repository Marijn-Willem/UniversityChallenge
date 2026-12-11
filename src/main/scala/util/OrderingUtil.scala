package util

object OrderingUtil {
  object OrderingReverseString extends Ordering[String] {
    override def compare(x: String, y: String): Int = -x.compareTo(y)
  }
}
