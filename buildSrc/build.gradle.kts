// Pomoćni kod za provere builda (N10, pregled 5.1): čist Java, bez ijedne zavisnosti i bez repozitorijuma.
// Isti izvor se kompajlira i u JVM testove aplikacije (app/build.gradle.kts, sourceSets test), pa je parser pod testom.
plugins {
    java
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
