import java.security.MessageDigest
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val releaseKeystoreBase64 = providers.environmentVariable("ANDROID_RELEASE_KEYSTORE_BASE64").orNull?.trim().orEmpty()
val releaseStorePassword = providers.environmentVariable("ANDROID_RELEASE_STORE_PASSWORD").orNull.orEmpty()
val releaseKeyAlias = providers.environmentVariable("ANDROID_RELEASE_KEY_ALIAS").orNull.orEmpty()
val releaseKeyPassword = providers.environmentVariable("ANDROID_RELEASE_KEY_PASSWORD").orNull.orEmpty()
val releaseSigningReady = listOf(releaseKeystoreBase64, releaseStorePassword, releaseKeyAlias, releaseKeyPassword).all { it.isNotBlank() }

android {
    namespace = "com.sumberbarokah.posparfumrefill"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sumberbarokah.parfummatrix"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val repoDebugKeystore = file("${rootDir}/debug.keystore")
    val releaseKeystoreFile = layout.buildDirectory.file("secure-signing/release-keystore.p12").get().asFile

    signingConfigs {
        if (releaseSigningReady) {
            create("releaseConfig") {
                if (!releaseKeystoreFile.isFile) {
                    releaseKeystoreFile.parentFile.mkdirs()
                    releaseKeystoreFile.writeBytes(Base64.getDecoder().decode(releaseKeystoreBase64))
                }
                storeFile = releaseKeystoreFile
                storeType = "PKCS12"
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
        if (repoDebugKeystore.exists()) {
            create("debugConfig") {
                storeFile = repoDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            if (repoDebugKeystore.exists()) {
                signingConfig = signingConfigs.getByName("debugConfig")
            }
        }
        release {
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("releaseConfig")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher.android)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

val generateDebugCentralCatalog by tasks.registering {
    group = "centralCatalog"
    description = "Generates encrypted DEBUG central catalog assets and DebugCentralCatalogKeyMaterial.kt before DEBUG compilation."

    val catalogCsvOverride = providers.gradleProperty("centralCatalogCsv").orNull
    val dictionaryCsvOverride = providers.gradleProperty("centralDictionaryCsv").orNull
    val catalogVersionValue = providers.gradleProperty("centralCatalogVersion").orElse("2026.12.22-dev.1")

    val pipelineScript = rootProject.file("tools/catalog_pipeline/generate_central_catalog.py")
    val aesCliJava = rootProject.file("tools/catalog_pipeline/AesGcmCli.java")
    val manifestFile = rootProject.file("tools/catalog_pipeline/central_catalog_uuid_manifest.json")
    val reportFile = rootProject.file("tools/catalog_pipeline/last_validation_report.json")

    val debugAssetDir = layout.projectDirectory.dir("src/debug/assets/central_catalog").asFile
    val debugEncFile = File(debugAssetDir, "central_catalog_debug.enc")
    val debugMetaFile = File(debugAssetDir, "central_catalog_debug_meta.json")
    val debugKotlinFile = layout.projectDirectory.file(
        "src/debug/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/DebugCentralCatalogKeyMaterial.kt"
    ).asFile

    val candidateCatalogCsvs = listOfNotNull(
        catalogCsvOverride?.let { rootProject.file(it) },
        rootProject.file("tools/catalog_pipeline/sources/Katalog_Pusat.csv"),
        rootProject.file("Katalog_Pusat.csv")
    )
    val candidateDictionaryCsvs = listOfNotNull(
        dictionaryCsvOverride?.let { rootProject.file(it) },
        rootProject.file("tools/catalog_pipeline/sources/Kamus_Notes.csv"),
        rootProject.file("Kamus_Notes.csv")
    )

    inputs.file(pipelineScript)
    inputs.file(aesCliJava)
    inputs.property("catalogVersion", catalogVersionValue)
    candidateCatalogCsvs.filter { it.isFile }.forEach { inputs.file(it) }
    candidateDictionaryCsvs.filter { it.isFile }.forEach { inputs.file(it) }

    outputs.file(debugEncFile)
    outputs.file(debugMetaFile)
    outputs.file(debugKotlinFile)

    doLast {
        val sourceCatalog = candidateCatalogCsvs.firstOrNull { it.isFile }
        val sourceDictionary = candidateDictionaryCsvs.firstOrNull { it.isFile }

        if (sourceCatalog != null) {
            val pythonCmd = listOf("python3", "python").firstOrNull { cmd ->
                try {
                    ProcessBuilder(cmd, "--version").start().waitFor() == 0
                } catch (_: Exception) {
                    false
                }
            } ?: throw GradleException(
                "T15 DEBUG catalog regeneration failed: python3/python is required to run tools/catalog_pipeline/generate_central_catalog.py."
            )

            val args = mutableListOf(
                pythonCmd,
                pipelineScript.absolutePath,
                "--catalog-csv", sourceCatalog.absolutePath,
                "--manifest", manifestFile.absolutePath,
                "--out-dir", debugAssetDir.absolutePath,
                "--report-out", reportFile.absolutePath,
                "--catalog-version", catalogVersionValue.get(),
                "--environment", "debug",
                "--generate-debug-key",
                "--debug-kotlin-out", debugKotlinFile.absolutePath
            )
            if (sourceDictionary != null) {
                args.add("--dictionary-csv")
                args.add(sourceDictionary.absolutePath)
            }

            val process = ProcessBuilder(args)
                .directory(rootProject.projectDir)
                .redirectErrorStream(true)
                .start()
            val outputText = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                if (debugKotlinFile.exists()) {
                    debugKotlinFile.delete()
                }
                throw GradleException(
                    "T15 DEBUG catalog generator failed (exit=$exitCode). Halting build so stale key material cannot be used.\n$outputText"
                )
            }
            logger.lifecycle("T15 DEBUG catalog regenerated from ${sourceCatalog.name}: $outputText")
        } else {
            val hasPrebuiltFiles = debugEncFile.isFile && debugMetaFile.isFile && debugKotlinFile.isFile
            val ktContent = if (debugKotlinFile.isFile) debugKotlinFile.readText(Charsets.UTF_8) else ""
            val isFallbackDummy = ktContent.contains("FALLBACK DUMMY") ||
                ktContent.contains("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
            if (!hasPrebuiltFiles || isFallbackDummy) {
                throw GradleException(
                    "T15 DEBUG catalog blocker: source CSV (tools/catalog_pipeline/sources/Katalog_Pusat.csv) is missing, " +
                        "and authentic generated DEBUG artifacts (central_catalog_debug.enc, central_catalog_debug_meta.json, " +
                        "non-dummy DebugCentralCatalogKeyMaterial.kt) are unavailable. Refusing to compile DEBUG with missing or dummy catalog material."
                )
            }
            logger.lifecycle("T15 DEBUG catalog source CSV absent; using verified pre-generated DEBUG asset & key material.")
        }
    }
}


val generateReleaseCentralCatalog by tasks.registering {
    group = "centralCatalog"
    description = "Generates encrypted PRODUCTION central catalog assets. The content key is provisioned only through a signed license QR."

    val catalogCsvOverride = providers.gradleProperty("centralCatalogCsv").orNull
    val dictionaryCsvOverride = providers.gradleProperty("centralDictionaryCsv").orNull
    val catalogVersionValue = providers.gradleProperty("centralCatalogVersion").orElse("2026.12.28-prod.1")
    val pipelineScript = rootProject.file("tools/catalog_pipeline/generate_central_catalog.py")
    val manifestFile = rootProject.file("tools/catalog_pipeline/central_catalog_uuid_manifest.json")
    val reportFile = rootProject.file("tools/catalog_pipeline/last_validation_report.json")
    val releaseAssetDir = layout.projectDirectory.dir("src/release/assets/central_catalog").asFile
    val releaseEncFile = File(releaseAssetDir, "central_catalog_production.enc")
    val releaseMetaFile = File(releaseAssetDir, "central_catalog_production_meta.json")
    val candidateCatalogCsvs = listOfNotNull(
        catalogCsvOverride?.let { rootProject.file(it) },
        rootProject.file("tools/catalog_pipeline/sources/Katalog_Pusat.csv"),
        rootProject.file("Katalog_Pusat.csv")
    )
    val candidateDictionaryCsvs = listOfNotNull(
        dictionaryCsvOverride?.let { rootProject.file(it) },
        rootProject.file("tools/catalog_pipeline/sources/Kamus_Notes.csv"),
        rootProject.file("Kamus_Notes.csv")
    )

    inputs.file(pipelineScript)
    inputs.property("catalogVersion", catalogVersionValue)
    candidateCatalogCsvs.filter { it.isFile }.forEach { inputs.file(it) }
    candidateDictionaryCsvs.filter { it.isFile }.forEach { inputs.file(it) }
    outputs.files(releaseEncFile, releaseMetaFile)

    doLast {
        val sourceCatalog = candidateCatalogCsvs.firstOrNull { it.isFile }
            ?: throw GradleException("RELEASE catalog source missing: tools/catalog_pipeline/sources/Katalog_Pusat.csv")
        val productionKey = System.getenv("CENTRAL_CATALOG_PRODUCTION_KEY_B64")?.trim().orEmpty()
        if (productionKey.isBlank()) {
            throw GradleException(
                "RELEASE catalog generation blocked: configure GitHub Actions secret CENTRAL_CATALOG_PRODUCTION_KEY_B64 (Base64 AES-256 key). " +
                    "Use the same key in Platform Administrator App when issuing signed catalog license QR responses."
            )
        }
        val pythonCmd = listOf("python3", "python").firstOrNull { cmd ->
            try { ProcessBuilder(cmd, "--version").start().waitFor() == 0 } catch (_: Exception) { false }
        } ?: throw GradleException("python3/python is required to generate the RELEASE central catalog.")

        val args = mutableListOf(
            pythonCmd,
            pipelineScript.absolutePath,
            "--catalog-csv", sourceCatalog.absolutePath,
            "--manifest", manifestFile.absolutePath,
            "--out-dir", releaseAssetDir.absolutePath,
            "--report-out", reportFile.absolutePath,
            "--catalog-version", catalogVersionValue.get(),
            "--environment", "production",
            "--key-env", "CENTRAL_CATALOG_PRODUCTION_KEY_B64"
        )
        candidateDictionaryCsvs.firstOrNull { it.isFile }?.let {
            args.add("--dictionary-csv")
            args.add(it.absolutePath)
        }

        val process = ProcessBuilder(args)
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .start()
        val outputText = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            releaseEncFile.delete()
            releaseMetaFile.delete()
            throw GradleException("RELEASE central catalog generation failed (exit=$exitCode).\n$outputText")
        }
        logger.lifecycle("Production central catalog generated: $outputText")
    }
}

val verifyReleaseCentralCatalog by tasks.registering {
    group = "centralCatalog"
    description = "Verifies production encrypted catalog assets before RELEASE compilation."
    dependsOn(generateReleaseCentralCatalog)

    val releaseAssetDir = layout.projectDirectory.dir("src/release/assets/central_catalog").asFile
    val releaseEncFile = File(releaseAssetDir, "central_catalog_production.enc")
    val releaseMetaFile = File(releaseAssetDir, "central_catalog_production_meta.json")

    doLast {
        if (!releaseEncFile.isFile || !releaseMetaFile.isFile) {
            throw GradleException("Missing production catalog ciphertext/metadata in src/release/assets/central_catalog.")
        }
        val meta = releaseMetaFile.readText(Charsets.UTF_8)
        val environmentMatch = Regex("\"environment\"\\s*:\\s*\"([^\"]+)\"").find(meta)
            ?: throw GradleException("Production catalog metadata missing environment.")
        if (environmentMatch.groupValues[1] != "production") {
            throw GradleException("RELEASE catalog metadata must declare environment=production.")
        }
        val actualSha256 = MessageDigest.getInstance("SHA-256")
            .digest(releaseEncFile.readBytes())
            .joinToString("") { b -> "%02x".format(b) }
        val shaMatch = Regex("\"ciphertext_sha256\"\\s*:\\s*\"([a-fA-F0-9]{64})\"").find(meta)
            ?: throw GradleException("Production catalog metadata missing ciphertext_sha256.")
        if (!actualSha256.equals(shaMatch.groupValues[1], ignoreCase = true)) {
            throw GradleException("Production catalog ciphertext SHA-256 does not match metadata.")
        }
        listOf(
            layout.projectDirectory.dir("src/main").asFile,
            layout.projectDirectory.dir("src/release").asFile
        ).forEach { dir ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                if (f.name.contains("DebugCentralCatalogKeyMaterial") || f.name.contains("central_catalog_debug")) {
                    throw GradleException("DEBUG catalog material leaked into RELEASE source tree: \${f.absolutePath}")
                }
            }
        }
    }
}

val verifyDebugCentralCatalog by tasks.registering {
    group = "centralCatalog"
    description = "Verifies DebugCentralCatalogKeyMaterial.kt exists in src/debug and matches central_catalog_debug.enc/.json before compileDebugKotlin."
    dependsOn(generateDebugCentralCatalog)

    val debugAssetDir = layout.projectDirectory.dir("src/debug/assets/central_catalog").asFile
    val debugEncFile = File(debugAssetDir, "central_catalog_debug.enc")
    val debugMetaFile = File(debugAssetDir, "central_catalog_debug_meta.json")
    val debugKotlinFile = layout.projectDirectory.file(
        "src/debug/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/DebugCentralCatalogKeyMaterial.kt"
    ).asFile

    doLast {
        if (!debugKotlinFile.isFile) {
            throw GradleException("Missing DEBUG source file before compileDebugKotlin: ${debugKotlinFile.absolutePath}")
        }
        if (!debugEncFile.isFile || !debugMetaFile.isFile) {
            throw GradleException("Missing DEBUG encrypted catalog assets in ${debugAssetDir.absolutePath}")
        }
        val ktText = debugKotlinFile.readText(Charsets.UTF_8)
        if (ktText.contains("FALLBACK DUMMY") || ktText.contains("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")) {
            throw GradleException("Invalid fallback dummy DebugCentralCatalogKeyMaterial.kt detected. Real generated key material is required.")
        }
        val requiredFragments = listOf(
            "package com.sumberbarokah.posparfumrefill.platform.centralcatalog",
            "internal object DebugCentralCatalogKeyMaterial",
            "const val ASSET_PATH: String =",
            "const val META_PATH: String =",
            "const val CATALOG_VERSION: String =",
            "const val CIPHERTEXT_SHA256: String =",
            "const val DEBUG_ONLY_CONTENT_KEY_B64: String ="
        )
        requiredFragments.forEach { fragment ->
            if (!ktText.contains(fragment)) {
                throw GradleException("DebugCentralCatalogKeyMaterial.kt missing expected declaration '$fragment'")
            }
        }

        val encBytes = debugEncFile.readBytes()
        val actualSha256 = MessageDigest.getInstance("SHA-256")
            .digest(encBytes)
            .joinToString("") { b -> "%02x".format(b) }
        val metaText = debugMetaFile.readText(Charsets.UTF_8)
        val shaMatch = Regex("\"ciphertext_sha256\"\\s*:\\s*\"([a-fA-F0-9]{64})\"").find(metaText)
            ?: throw GradleException("central_catalog_debug_meta.json missing ciphertext_sha256")
        val metaSha256 = shaMatch.groupValues[1].lowercase()
        if (!actualSha256.equals(metaSha256, ignoreCase = true)) {
            throw GradleException(
                "central_catalog_debug.enc SHA-256 ($actualSha256) does not match metadata ($metaSha256). Regenerate DEBUG catalog."
            )
        }
        if (!ktText.contains(metaSha256)) {
            throw GradleException(
                "DebugCentralCatalogKeyMaterial.kt CIPHERTEXT_SHA256 does not match central_catalog_debug_meta.json ($metaSha256)."
            )
        }

        listOf(
            layout.projectDirectory.dir("src/main").asFile,
            layout.projectDirectory.dir("src/release").asFile
        ).forEach { dir ->
            if (dir.exists()) {
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    if (f.name.contains("DebugCentralCatalogKeyMaterial") || f.name.contains("central_catalog_debug")) {
                        throw GradleException("SECURITY VIOLATION: DEBUG catalog file leaked into ${f.absolutePath}")
                    }
                }
            }
        }
    }
}

tasks.matching { task ->
    task.name in setOf(
        "kspReleaseKotlin",
        "compileReleaseKotlin",
        "mergeReleaseAssets",
        "generateReleaseAssets"
    )
}.configureEach {
    dependsOn(verifyReleaseCentralCatalog)
}

tasks.matching { task ->
    task.name in setOf(
        "kspDebugKotlin",
        "compileDebugKotlin",
        "mergeDebugAssets",
        "generateDebugAssets"
    )
}.configureEach {
    dependsOn(verifyDebugCentralCatalog)
}

val validateReleaseSigning by tasks.registering {
    group = "verification"
    description = "Validates mandatory RELEASE signing credentials before signing or packaging a RELEASE artifact."
    doLast {
        if (!releaseSigningReady) {
            throw GradleException(
                "RELEASE APK signing blocked: configure ANDROID_RELEASE_KEYSTORE_BASE64, ANDROID_RELEASE_STORE_PASSWORD, ANDROID_RELEASE_KEY_ALIAS, and ANDROID_RELEASE_KEY_PASSWORD GitHub secrets."
            )
        }
    }
}

tasks.matching { task ->
    task.name in setOf(
        "validateSigningRelease",
        "packageRelease",
        "assembleRelease",
        "createReleaseApkListingFileRedirect",
        "packageReleaseBundle",
        "signReleaseBundle",
        "bundleRelease",
        "packageReleaseUniversalApk"
    )
}.configureEach {
    dependsOn(validateReleaseSigning)
}
