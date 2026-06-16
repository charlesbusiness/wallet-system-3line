#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

# Resolve maven home
MAVEN_HOME="$( cd -P "$( dirname "$0" )" && pwd )"

MAVEN_OPTS="${MAVEN_OPTS:-""}"

# Determine the Java command to use to start the JVM.
if [ -n "$JAVA_HOME" ] ; then
    if [ -x "$JAVA_HOME/jre/sh/java" ] ; then
        JAVACMD="$JAVA_HOME/jre/sh/java"
    else
        JAVACMD="$JAVA_HOME/bin/java"
    fi
    if [ ! -x "$JAVACMD" ] ; then
        echo "ERROR: JAVA_HOME is set to an invalid directory: $JAVA_HOME" >&2
        exit 1
    fi
else
    JAVACMD="java"
    which java >/dev/null 2>&1 || { echo "ERROR: JAVA_HOME is not set and no 'java' command could be found." >&2; exit 1; }
fi

# Create a temporary dir
if [ -z "$TMPDIR" ]; then
  TMPDIR="/tmp"
fi

JARFILE="$MAVEN_HOME/.mvn/wrapper/maven-wrapper.jar"
if [ -r "$JARFILE" ]; then
    exec "$JAVACMD" $MAVEN_OPTS $MVNW_OPTS \
      -classpath "$JARFILE" \
      -Dmaven.home="$MAVEN_HOME" \
      -Dmaven.multiModuleProjectDirectory="$MAVEN_HOME" \
      org.apache.maven.wrapper.MavenWrapperMain "$@"
else
    echo "Cannot find $JARFILE" >&2
    exit 1
fi
