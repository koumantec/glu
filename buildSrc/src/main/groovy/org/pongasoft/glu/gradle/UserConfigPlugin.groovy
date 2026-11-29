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

/**
 * Reads the (optional) user configuration and exposes it as <code>userConfig</code>
 * (a {@link ConfigObject}). Files are looked up (last one wins) in:
 * <code>./</code>, <code>~/.${project.group}/</code>, <code>~/.gradle/</code> and <code>~/.</code>
 * for <code>userConfig.properties</code> and <code>userConfig-${project.name}.properties</code>.
 * <code>-PuserConfig.properties=xxx</code> overrides the whole list.
 */
class UserConfigPlugin implements Plugin<Project>
{
  void apply(Project project)
  {
    Properties p = new Properties()
    p['project.name'] = project.name
    ConfigObject userConfig = new ConfigSlurper().parse(p)

    filesToLoad(project).each { File f ->
      if(f.exists())
      {
        try
        {
          def slurper = new ConfigSlurper()
          slurper.setBinding([userConfig: userConfig])
          userConfig.merge(slurper.parse(f.toURI().toURL()))
          project.logger.info "Loaded user config [${f}]"
        }
        catch(Exception e)
        {
          project.logger.warn "Exception while parsing ${f}: ${e.message}... skipping"
        }
      }
    }

    project.extensions.extraProperties.set('userConfig', userConfig)
  }

  static Collection<File> filesToLoad(Project project)
  {
    if(project.hasProperty('userConfig.properties'))
      return [new File(project.property('userConfig.properties').toString())]

    def home = new File(System.getProperty('user.home'))
    def names = ['userConfig.properties', "userConfig-${project.name}.properties".toString()]
    def files = new LinkedHashSet<File>()
    names.each { files << project.file(it) }
    names.each { files << new File(home, ".${project.group}/${it}") }
    names.each { files << new File(home, ".gradle/${it}") }
    names.each { files << new File(home, ".${it}") }
    return files
  }

  static ConfigObject getConfig(Project project)
  {
    def root = project.rootProject
    root.extensions.extraProperties.has('userConfig') ?
      (ConfigObject) root.extensions.extraProperties.get('userConfig') :
      new ConfigObject()
  }
}
