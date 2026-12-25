# JourneyMap GTNH

Source code and build resources for JourneyMap 1.7.10, maintained by GTNewHorizons.

## Requirements

* Java 17 JDK
* IntelliJ IDEA

## Environment Setup

### 1. Git the JourneyMap source

Check out a branch of the JourneyMap GIT repo to a directory called journeymap.  For example:

```sh
    git clone https://github.com/GTNewHorizons/journeymap-legacy.git
    cd journeymap-legacy
    git fetch && git checkout (branchname)
```

### 2. Setup JourneyMap with Forge for IntelliJ IDEA

* In a command window, go into the journeymap directory and invoke the Gradle build to setup the workspace:

```
    gradlew.bat build
```

* Open the journeymap-legacy folder in IDEA
* Import Project from Gradle if prompted

### 3. Build the jars

* For releases, ensure all your changes are commited and create a git tag named after the version you want to build, e.g. `5.1.4p8`.
* If you don't make a dedicated tag, metadata about your current git branch will be automatically appended to create a unique jar version, e.g. `5.1.4p8-my-branch.1+c5c1d4797c`
* You can also set the environment variable `VERSION` when running Gradle to any version to fully override the automatic version assignment, e.g. `VERSION=5.1.4p8`
* To get the current version use `./gradlew printVersion`
* Build using Gradle (build.gradle) > build
* The end result will be in `build/libs/journeymap*.jar`