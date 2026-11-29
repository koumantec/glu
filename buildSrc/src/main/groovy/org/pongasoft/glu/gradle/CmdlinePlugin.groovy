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

import org.apache.tools.ant.filters.ReplaceTokens
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Delete
import org.gradle.api.artifacts.Configuration
import org.gradle.api.plugins.BasePlugin
import org.gradle.api.tasks.bundling.Compression
import org.gradle.api.tasks.bundling.Tar

/**
 * Port of the <code>org.linkedin.cmdline</code> plugin (gradle-plugins 2.2.8) to gradle 9.
 *
 * Adds the <code>cmdline</code> extension and the following tasks:
 * <ul>
 *   <li><code>package-assemble</code>: assembles the exploded package</li>
 *   <li><code>package</code>: creates the tar.gz of the package</li>
 *   <li><code>package-install</code> / <code>package-clean-install</code> (unless
 *       <code>noPackageInstallTask</code>)</li>
 * </ul>
 * The <code>lib</code> configuration is copied into the <code>lib</code> folder of the package.
 */
class CmdlinePlugin implements Plugin<Project>
{
  public static final String LIB_CONFIGURATION = 'lib'

  void apply(Project project)
  {
    project.pluginManager.apply(BasePlugin)

    Configuration lib = project.configurations.findByName(LIB_CONFIGURATION) ?:
      project.configurations.create(LIB_CONFIGURATION)
    lib.canBeConsumed = false

    CmdlineExtension ext = project.extensions.create('cmdline', CmdlineExtension, project)
    ext.resourcesConfigurations[lib] = 'lib'

    // always start from an empty folder (otherwise jars removed from the dependencies
    // would linger in the package)
    def packageAssembleCleanTask = project.tasks.register('package-assemble-clean', Delete) { t ->
      t.description = "Deletes the exploded package"
      t.group = 'cmdline'
      t.delete { ext.assemblePackageFile }
    }

    def packageAssembleTask = project.tasks.register('package-assemble') { t ->
      t.description = "Assembles the package (exploded)"
      t.group = 'cmdline'
      t.dependsOn packageAssembleCleanTask
      t.notCompatibleWithConfigurationCache("uses project at execution time")
      t.doLast {
        File assembleDir = ext.assemblePackageFile

        ext.resourcesConfigurations.each { c, dir ->
          Configuration configuration = c instanceof Configuration ? c : project.configurations.findByName(c.toString())
          if(dir instanceof String)
            dir = new File(assembleDir, dir)
          if(configuration)
          {
            def files = configuration.resolve()
            if(files)
            {
              project.copy {
                from files
                into dir
              }
            }
          }
        }

        ext.resources.each { resource ->
          def resourceInto = assembleDir
          def replaceTokens = true
          def replaceTokensInclude = '**/*'
          def replaceTokensExclude = null
          def resourceFrom

          if(resource instanceof Map)
          {
            resourceInto = resource.into ?: resourceInto
            replaceTokens = resource.replaceTokens == null ? replaceTokens : resource.replaceTokens
            replaceTokensInclude = resource.replaceTokensInclude
            replaceTokensExclude = resource.replaceTokensExclude
            resourceFrom = resource.from
          }
          else
          {
            resourceFrom = resource
          }

          if(!resourceFrom)
            throw new IllegalArgumentException("missing 'from' for ${resource}")

          project.copy {
            duplicatesStrategy = 'include'
            if(replaceTokens && ext.replacementTokens)
            {
              from(resourceFrom) {
                if(replaceTokensInclude)
                  include replaceTokensInclude
                if(replaceTokensExclude)
                  exclude replaceTokensExclude
                filter(tokens: ext.replacementTokens, ReplaceTokens)
              }
              from(resourceFrom) {
                if(replaceTokensInclude)
                  exclude replaceTokensInclude
                if(replaceTokensExclude)
                  include replaceTokensExclude
              }
            }
            else
            {
              from(resourceFrom)
            }
            into resourceInto
          }
        }

        ext.folders?.each { project.mkdir(new File(assembleDir, it.toString())) }

        project.logger.lifecycle("Assembled package [${assembleDir}]")
      }
    }

    project.afterEvaluate {
      packageAssembleTask.configure { t ->
        def deps = ext.dependsOn
        if(deps)
          t.dependsOn(deps)
        ext.resourcesConfigurations.keySet().each { c ->
          Configuration configuration = c instanceof Configuration ? c : project.configurations.findByName(c.toString())
          if(configuration)
            t.dependsOn(configuration)
        }
      }

      def packageTask = project.tasks.register('package', Tar) { Tar t ->
        t.description = "Creates the package"
        t.group = 'cmdline'
        t.dependsOn(packageAssembleTask)
        def root = ext.includeRoot ? ext.assemblePackageFile.parentFile : ext.assemblePackageFile
        t.from(root) {
          include(ext.includeRoot ? "${ext.assemblePackageFile.name}/**".toString() : '**')
        }
        t.compression = ext.compression
        t.destinationDirectory.set(ext.packageFile.parentFile)
        t.archiveFileName.set(ext.packageFile.name)
        t.doLast { project.logger.lifecycle("Created package [${ext.packageFile}]") }
      }

      // the package is part of 'assemble'
      project.tasks.named('assemble').configure { it.dependsOn(packageTask) }

      if(!ext.noPackageInstallTask)
      {
        project.tasks.register('package-install') { t ->
          t.description = "Installs the package (locally)"
          t.group = 'cmdline'
          t.dependsOn(packageTask)
          t.notCompatibleWithConfigurationCache("uses project at execution time")
          t.doLast {
            def installDir = ext.installDir
            if(ext.includeRoot && installDir.name == ext.packageName)
              installDir = installDir.parentFile
            project.copy {
              from project.tarTree(ext.packageFile)
              into installDir
            }
            project.logger.lifecycle("Installed in ${ext.installDir}")
          }
        }

        project.tasks.register('package-clean-install') { t ->
          t.description = "Cleans the installed package"
          t.group = 'cmdline'
          t.notCompatibleWithConfigurationCache("uses project at execution time")
          t.doLast {
            project.delete ext.installFile
            project.logger.lifecycle("Deleted [${ext.installFile}]")
          }
        }
      }
    }
  }
}

class CmdlineExtension
{
  def dependsOn = []
  boolean includeRoot = true
  String basePackageName
  String packageClassifier
  String packageVersion
  String packageName
  File assemblePackageDir
  File assemblePackageFile
  File packageDir
  File packageFile
  File installDir
  File installFile
  boolean noPackageInstallTask = false
  Map<String, String> replacementTokens = [:]

  /**
   * Each entry is either something that can be used in a copy <code>from</code> or a map with
   * <code>from</code>, <code>into</code>, <code>replaceTokens</code>,
   * <code>replaceTokensInclude</code>, <code>replaceTokensExclude</code>
   */
  def resources = ['src/cmdline/resources']
  def folders = ['logs']
  Compression compression = Compression.GZIP
  String packageExtension

  /**
   * key is configuration (or its name), value is folder (relative to assemblePackageFile if String)
   */
  Map resourcesConfigurations = [:]

  private final Project _project

  CmdlineExtension(Project project)
  {
    _project = project
    basePackageName = project.name
  }

  String getPackageVersion()
  {
    packageVersion ?: _project.version.toString()
  }

  String getPackageName()
  {
    if(packageName)
      return packageName
    def res = [basePackageName]
    if(packageClassifier)
      res << packageClassifier
    res << getPackageVersion()
    return res.join('-')
  }

  def getDependsOn()
  {
    if(dependsOn == null)
      return null
    if(dependsOn)
      return dependsOn
    return _project.tasks.findByName('jar') ? ['jar'] : null
  }

  File getAssemblePackageFile()
  {
    assemblePackageFile ?: new File(getAssemblePackageDir(), getPackageName())
  }

  File getAssemblePackageDir()
  {
    assemblePackageDir ?: _project.layout.buildDirectory.dir("package").get().asFile
  }

  File getPackageDir()
  {
    packageDir ?: _project.layout.buildDirectory.dir("distributions").get().asFile
  }

  File getPackageFile()
  {
    packageFile ?: new File(getPackageDir(), "${getPackageName()}.${getPackageExtension()}")
  }

  File getInstallDir()
  {
    if(installDir)
      return installDir
    def dir = UserConfigPlugin.getConfig(_project).top.install.dir
    return dir ? new File(dir.toString()) : _project.layout.buildDirectory.dir("install").get().asFile
  }

  File getInstallFile()
  {
    installFile ?: new File(getInstallDir(), getPackageName())
  }

  String getPackageExtension()
  {
    packageExtension ?: compression.defaultExtension
  }

  void setCompression(String value)
  {
    compression = Compression.valueOf(value?.toUpperCase())
  }

  void setReplacementTokens(Map tokens)
  {
    tokens?.each { k, v -> replacementTokens[k.toString()] = v.toString() }
  }
}
