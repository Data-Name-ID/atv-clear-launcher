package tv.dom.home.data

import tv.dom.home.R

/** Свои обложки вместо баннеров приложений. */
object Covers {
    /** Увеличить, если обложка изменилась: иначе на экране останется старая картинка из кэша. */
    private const val VERSION = 3

    private val byPackage = mapOf(
        "com.github.dimzon.smartrutube.beta" to R.drawable.cover_smartrutube,
    )

    fun of(pkg: String): Int? = byPackage[pkg]

    /** Добавка к имени файла в кэше картинок. */
    fun key(pkg: String): String = if (pkg in byPackage) "-cover$VERSION" else ""
}
