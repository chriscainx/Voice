plugins {
  id("voice.library")
}

kotlin {
  explicitApi()
}

dependencies {
  api(projects.core.data.api)
  implementation(projects.core.common)
  implementation(projects.core.logging.api)

  implementation(libs.media3.inspector)
  implementation(libs.coroutines.guava)
}
