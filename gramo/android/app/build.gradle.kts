import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// La firma vive fuera del repositorio: firma.properties con archivo, clave y alias.
val firma = Properties().apply { rootProject.file("firma.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

android {
    namespace = "es.gramo.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "es.gramo.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += (findProperty("abi") as String? ?: "arm64-v8a") }
    }
    signingConfigs {
        if (firma.containsKey("archivo")) create("propia") {
            storeFile = file(firma.getProperty("archivo"))
            storePassword = firma.getProperty("clave")
            keyAlias = firma.getProperty("alias")
            keyPassword = firma.getProperty("clave")
        }
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.findByName("propia") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies { implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0") }

// La web es la misma que en el navegador; aquí solo cambia la letra, que va dentro de la app.
val copiarWeb by tasks.registering {
    val origen = rootProject.file("../index.html")
    val destino = file("src/main/assets/index.html")
    inputs.file(origen); outputs.file(destino)
    doLast {
        val enlace = Regex("<link rel=\"stylesheet\" href=\"https://fonts.googleapis.com[^>]*>")
        val t = origen.readText()
        check(enlace.containsMatchIn(t))
        destino.writeText(t.replace(enlace, "<style>@font-face{font-family:Onest;src:url(fonts/onest.woff2) format('woff2');font-weight:400 700}</style>"))
    }
}
tasks.named("preBuild") { dependsOn(copiarWeb) }
