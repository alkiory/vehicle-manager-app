import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.example.vehiclemanager"
    compileSdk = 35

    val versionProps = Properties()
    val versionPropsFile = rootProject.file("version.properties")
    if (versionPropsFile.exists()) {
        versionPropsFile.inputStream().use { versionProps.load(it) }
    }
    val appVersionCode = versionProps.getProperty("versionCode", "8").toInt()
    val appVersionName = versionProps.getProperty("versionName", "0.5.2")

    defaultConfig {
        applicationId = "com.example.vehiclemanager"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    sourceSets {
        getByName("test").resources.srcDir("../../shared/backup-fixtures")
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            // Esto cambia el ID en debug a: com.example.vehiclemanager.debug
            applicationIdSuffix = ".debug"
            resValue("string", "app_name", "Vehicle Manager (Dev)")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.navigation)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.manager.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.core.splashscreen)

    ksp(libs.androidx.room.compiler)
    ksp(libs.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.robolectric)

    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.test.runner)
}

// Automated version bump: ./gradlew :app:bumpVersion -Pbump=patch|minor|major
// or ./gradlew :app:bumpVersion -Pversion=1.2.3
tasks.register("bumpVersion") {
    group = "versioning"
    description = "Bumps versionCode and versionName in version.properties"
    doLast {
        val propsFile = rootProject.file("version.properties")
        val props = Properties()
        propsFile.inputStream().use { props.load(it) }
        val oldCode = props.getProperty("versionCode").toInt()
        val oldName = props.getProperty("versionName")
        val newCode = oldCode + 1
        val userVersion = project.findProperty("version")?.toString()
        val newName = if (userVersion != null && userVersion != "unspecified") {
            userVersion
        } else {
            val bumpType = (project.findProperty("bump") ?: "patch").toString()
            val parts = oldName.split(".")
            val major = parts.getOrElse(0) { "0" }.toInt()
            val minor = parts.getOrElse(1) { "0" }.toInt()
            val patch = parts.getOrElse(2) { "0" }.toInt()
            when (bumpType) {
                "major" -> "${major + 1}.0.0"
                "minor" -> "$major.${minor + 1}.0"
                else -> "$major.$minor.${patch + 1}"
            }
        }
        props.setProperty("versionCode", newCode.toString())
        props.setProperty("versionName", newName)
        propsFile.outputStream().use { props.store(it, "Auto-generated by bumpVersion task") }
        println("Version bumped: $oldName ($oldCode) -> $newName ($newCode)")
    }
}

// Creates and pushes a git tag for the current version, triggering the GitHub Actions release workflow.
tasks.register("releaseTag") {
    notCompatibleWithConfigurationCache("Runs git commands")
    group = "release"
    description = "Tags the current commit with version.properties versionName and pushes it to origin"
    doLast {
        val props = Properties()
        rootProject.file("version.properties").inputStream().use { props.load(it) }
        val tagName = props.getProperty("versionName")
        exec {
            workingDir = rootProject.projectDir
            commandLine("git", "tag", "-a", tagName, "-m", "Release $tagName")
            isIgnoreExitValue = true
        }
        exec {
            workingDir = rootProject.projectDir
            commandLine("git", "push", "origin", tagName)
        }
        println("Tagged and pushed $tagName. GitHub Actions will create the release.")
    }
}
