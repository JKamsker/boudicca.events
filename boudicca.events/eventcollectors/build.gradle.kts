plugins {
    id("boudicca-springboot-app-nodevtools") // devtools fuck up a lot in here... one example is log capturing and the whole Collections api...
}

group = "events.boudicca"

dependencies {
    implementation(project(":boudicca.base:eventcollector-client"))
    implementation(libs.jsoup)
    implementation(libs.rometools)
    implementation(libs.klaxon)
    implementation(libs.flexmark.html2md)
}

springBoot {
    mainClass.set("events.boudicca.eventcollector.BoudiccaEventCollectorsKt")
}

docker {
    imageName = "events-eventcollectors"
}

tasks.register<JavaExec>("checkCollectors") {
    group = "verification"
    description = "Runs eventcollectors against the real websites and fails if they do not work anymore, use --args=\"name1 name2\" to only run some of them"
    mainClass.set("events.boudicca.eventcollector.CollectorCheckKt")
    classpath = sourceSets["main"].runtimeClasspath
    jvmArgs("-Dstdout.encoding=UTF-8")
}
