/*
 * Copyright (c) 2026 Yan Pujante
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

package org.linkedin.glu.console

import grails.boot.GrailsApp
import grails.boot.config.GrailsAutoConfiguration

/**
 * Entry point of the console (grails 8).
 *
 * The external configuration files (<code>glu-console-webapp.groovy</code>) are imported via
 * <code>spring.config.import</code> (see <code>application.yml</code>).
 */
class Application extends GrailsAutoConfiguration
{
  static void main(String[] args)
  {
    GrailsApp.run(Application, args)
  }

  /**
   * The GORM entities defined in the orchestration engine (they used to be added by the
   * external-domain-classes grails plugin)
   */
  @Override
  Collection<String> packageNames()
  {
    super.packageNames() + [
      'org.linkedin.glu.orchestration.engine.delta',
      'org.linkedin.glu.orchestration.engine.commands'
    ]
  }

  @Override
  protected boolean limitScanningToApplication()
  {
    return false
  }
}
