plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mchsofts.cultivo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.mchsofts.cultivo"
        minSdk = 24
        targetSdk = 37
        versionCode = 13
        val gamesId = providers.gradleProperty("PGS_PROJECT_ID").orElse("0").get()
        require(gamesId.matches(Regex("[0-9]+")))
        resValue("string", "games_project_id", gamesId)
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        resValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation("com.badlogicgames.gdx:gdx-backend-headless:1.14.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
val natives = configurations.create("natives")
dependencies {
    implementation("com.badlogicgames.gdx:gdx-backend-android:1.14.0")
    implementation("com.badlogicgames.gdx:gdx:1.14.0")
    implementation("com.google.android.gms:play-services-games-v2:21.0.0")
    implementation("com.google.android.gms:play-services-ads:24.7.0")
    for (abi in listOf("arm64-v8a","armeabi-v7a","x86","x86_64"))
        natives("com.badlogicgames.gdx:gdx-platform:1.14.0:natives-$abi")
}
val extractGdx = tasks.register<Sync>("extractGdx") {
    for (jar in natives.files) {
        from(zipTree(jar)) {
            include("*.so")
            into(jar.name.substringAfter("natives-").removeSuffix(".jar"))
        }
    }
    into(layout.buildDirectory.dir("gdxLibs"))
}
android.sourceSets["main"].jniLibs.srcDir("build/gdxLibs")
tasks.named("preBuild").configure { dependsOn(extractGdx) }




