rootProject.name = "soroban-quest-server"

// Бизнес-модули и независимо запускаемые сервисы — отдельные Gradle-проекты.
// Границы модулей проверяются компилятором: всё, что помечено `internal`,
// физически недоступно из других модулей.
include(
    ":shared",
    ":modules:identity",
    ":modules:training",
    ":modules:progression",
    ":modules:leaderboard",
    ":api:rest",
    ":bootstrap",
)

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

include(":platform", ":services:gateway", ":services:identity", ":services:training", ":services:progression", ":services:leaderboard")
