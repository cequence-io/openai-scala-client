object Dependencies {

  object Versions {
    val wsClient = "1.3.0"
    val scalaMock = "6.0.0"
    // 1.5.x needs JDK 17 - the library targets JDK 11
    val logback = "1.4.14"
    // tests only: mockito-4-11 brings Byte Buddy 1.12, which cannot mock on JDK 25+ ("Cannot call
    // abstract real method"); scalatestplus' Mockito 5 artifacts need Scala 3.3, which the 3.2.2
    // line cannot read - so the Byte Buddy under Mockito 4.11 is raised instead (Java 8 bytecode)
    val byteBuddy = "1.18.17"
  }
}
