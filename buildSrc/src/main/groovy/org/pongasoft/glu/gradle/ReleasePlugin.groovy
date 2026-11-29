/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2011-2021 Yan Pujante
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.pongasoft.glu.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.maven.MavenPublication

/**
 * Replaces the <code>org.linkedin.release</code> plugin: publishes the java component (and the
 * cmdline package when present) to a local maven repository
 * (<code>userConfig.top.release.dir</code> or <code>${topBuildDir}/release</code>) using
 * <code>maven-publish</code>. The <code>release</code> task is a shortcut.
 */
class ReleasePlugin implements Plugin<Project>
{
  void apply(Project project)
  {
    project.pluginManager.apply('maven-publish')

    def releaseDir = UserConfigPlugin.getConfig(project).top.release.dir ?:
      "${project.rootProject.findProperty('topBuildDir') ?: project.rootProject.layout.buildDirectory.get().asFile}/release"

    project.publishing {
      repositories {
        maven {
          name = 'release'
          url = project.uri(releaseDir.toString())
        }
      }
    }

    project.afterEvaluate {
      project.publishing {
        publications {
          release(MavenPublication) { MavenPublication pub ->
            if(project.components.findByName('java'))
            {
              pub.from(project.components.java)
            }
            def packageTask = project.tasks.findByName('package')
            if(packageTask)
            {
              pub.artifact(packageTask) {
                extension = 'tgz'
              }
            }
            pub.pom {
              name = project.name
              description = 'glu Deployment Automation Platform'
              url = 'http://github.com/pongasoft/glu'
              licenses {
                license {
                  name = 'The Apache Software License, Version 2.0'
                  url = 'http://www.apache.org/licenses/LICENSE-2.0'
                }
              }
            }
          }
        }
      }

      project.tasks.register('release') { t ->
        t.group = 'publishing'
        t.description = "Releases the artifacts to ${releaseDir}"
        t.dependsOn('publishReleasePublicationToReleaseRepository')
      }
    }
  }
}
