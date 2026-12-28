plugins { alias(libs.plugins.spring.boot) }
group = "com.sorobanquest.services"
dependencies { implementation(project(":platform")) }
tasks.withType<org.springframework.boot.gradle.tasks.bundling.BootJar> { archiveFileName.set("app.jar") }
