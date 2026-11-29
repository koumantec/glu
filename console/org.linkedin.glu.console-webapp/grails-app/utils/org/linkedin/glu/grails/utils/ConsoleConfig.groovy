/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2013 Yan Pujante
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

package org.linkedin.glu.grails.utils

import grails.core.GrailsApplication
import grails.core.support.GrailsApplicationAware

/**
 * @author ypujante@linkedin.com */
class ConsoleConfig implements GrailsApplicationAware
{
  static ConsoleConfig INSTANCE = null

  static ConsoleConfig getInstance()
  {
    if(INSTANCE == null)
      throw new IllegalStateException("ConsoleConfig not initialized")

    return INSTANCE
  }

  static void setInstance(ConsoleConfig config)
  {
    INSTANCE = config
  }

  /**
   * Map containing defaults for the console 
   */
  def defaults

  /**
   * Map (<code>ConfigObject</code>) configuration parameters
   */
  def config

  @Override
  void setGrailsApplication(GrailsApplication grailsApplication)
  {
    config = grailsApplication.config
    defaults = toPlainCollections(config.getProperty('console.defaults', Map, [:]))
  }

  /**
   * The grails 8 configuration is made of <code>NavigableMap</code> (which are not plain maps:
   * not cloneable, ...): the console code (and the orchestration engine) expects plain maps / lists.
   */
  static def toPlainCollections(def o)
  {
    switch(o)
    {
      case Map:
        def res = new LinkedHashMap()
        o.each { k, v -> res[k] = toPlainCollections(v) }
        return res

      case Collection:
        return o.collect { toPlainCollections(it) }

      default:
        return o
    }
  }

  def getDefault(String name)
  {
    return defaults[name]
  }

  def propertyMissing(String name)
  {
    config."${name}"
  }

  boolean isFeatureEnabled(feature)
  {
    return org.linkedin.groovy.util.config.Config.getOptionalBoolean(getDefault('features'),
                                                                     feature,
                                                                     false)
  }

  void disableFeature(feature)
  {
    def features = defaults.features
    if(!features)
    {
      features = [:]
      defaults.features = features
    }
    features[feature] = false
  }
}
