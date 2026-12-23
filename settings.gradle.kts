pluginManagement {
    // Listed here because sage.settings itself brings the Android and Kotlin plugins, before it can add repositories.
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // SAGE's settings plugin must be resolvable before any catalog exists, so it is included here.
    includeBuild("sage/sage-build-logic/sage-settings")
}

// Copies local.properties into sage/, sets the plugin/library repositories, the `libs` catalog
// (sage/gradle/libs.versions.toml) and TYPESAFE_PROJECT_ACCESSORS.
plugins {
    id("sage.settings")
}

includeBuild("sage/sage-build-logic")
includeBuild("sage")

// Google, Maven Central, the `libs` catalog and FAIL_ON_PROJECT_REPOS come from sage.settings. The
// only additional repository is JitPack, where SupportSQLite (`libs.support.sqlite`, from SAGE's
// catalog) is published.
dependencyResolutionManagement {
    repositories {
        maven {
            url = uri("https://jitpack.io")
        }
    }
}

rootProject.name = "VGLeadSheets"

include(
    ":apps:android",
    ":apps:jvm",
    ":benchmark",

    ":vgls:android:activity:real",
    ":vgls:android:analytics:real",
    ":vgls:android:analytics:di",
    ":vgls:android:icons:real",
    ":vgls:android:offline:real",
    ":vgls:android:storage:common:di",
    ":vgls:android:ui:previews:real",
    ":vgls:android:wakelocks:real",
    ":vgls:android:wakelocks:di",

    ":vgls:common:appcomm:api",
    ":vgls:common:appcomm:real",
    ":vgls:common:analytics:api",
    ":vgls:common:analytics:fake",
    ":vgls:common:bitmaps:real",
    ":vgls:common:conversion:api",
    ":vgls:common:conversion:real",
    ":vgls:common:conversion:di",
    ":vgls:common:environment:api",
    ":vgls:common:fixture:api",
    ":vgls:common:fixture:real",
    ":vgls:common:fixture:database:real",
    ":vgls:common:fixture:fake",
    ":vgls:common:fixture:reset:real",
    ":vgls:common:strings:api",
    ":vgls:common:trace:api",
    ":vgls:common:telemetry:api",
    ":vgls:common:telemetry:real",
    ":vgls:common:telemetry:di",
    ":vgls:common:telemetry:fake",
    ":vgls:common:testing",
    ":vgls:common:timers:api",
    ":vgls:common:uitest",
    ":vgls:common:database:api",
    ":vgls:common:database:real",
    ":vgls:common:database:di",
    ":vgls:common:images:api",
    ":vgls:common:images:real",
    ":vgls:common:licenses:real",
    ":vgls:common:nav:api",
    ":vgls:common:nav:real",
    ":vgls:common:downloader:api",
    ":vgls:common:downloader:real",
    ":vgls:common:downloader:fake",
    ":vgls:common:model:api",
    ":vgls:common:network:api",
    ":vgls:common:network:real",
    ":vgls:common:network:fake",
    ":vgls:common:notif:api",
    ":vgls:common:offline:api",
    ":vgls:common:offline:real",
    ":vgls:common:offline:di",
    ":vgls:common:pdf:api",
    ":vgls:common:pdf:real",
    ":vgls:common:repository:api",
    ":vgls:common:repository:real",
    ":vgls:common:repository:di",
    ":vgls:common:scaffold:real",
    ":vgls:common:settings:display:real",
    ":vgls:common:settings:part:real",
    ":vgls:common:ui:components:api",
    ":vgls:common:ui:fonts:real",
    ":vgls:common:ui:list:api",
    ":vgls:common:ui:theme:api",
    ":vgls:common:urlinfo:api",
    ":vgls:common:urlinfo:real",
    ":vgls:common:versions:real",
    ":vgls:common:viewmodel:real",
    ":vgls:common:viewmodel:base:real",
    ":vgls:common:wakelocks:api",
    ":vgls:common:wakelocks:fake",

    ":features:all:di",
    ":features:browse:real",
    ":features:composers:detail:real",
    ":features:composers:list:real",
    ":features:difficulty:list:real",
    ":features:difficulty:values:real",
    ":features:games:detail:real",
    ":features:games:list:real",
    ":features:favorites:real",
    ":features:setlists:real",
    ":features:home:real",
    ":features:menu:real",
    ":features:offline:content:real",
    ":features:offline:updates:real",
    ":features:parts:real",
    ":features:search:real",
    ":features:songs:detail:real",
    ":features:songs:list:real",
    ":features:tags:list:real",
    ":features:tags:songs:real",
    ":features:tags:values:real",
    ":features:topbar:real",
    ":features:updates:real",
    ":features:viewer:real"
)
