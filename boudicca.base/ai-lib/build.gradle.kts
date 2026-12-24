plugins {
    id("boudicca-kotlin")
    id("boudicca-publish")
}

dependencies {
    api(project(":boudicca.base:common-model"))
    api(project(":boudicca.base:fetcher-lib"))
    implementation(libs.jackson.databind)
    implementation(libs.jedis)
}
