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

package org.linkedin.glu.console.interceptors

import jakarta.servlet.http.HttpServletResponse

/**
 * Makes sure that a current fabric is selected before executing any action of the controllers
 * that need one (was the <code>beforeInterceptor</code> of each of these controllers: controller
 * interceptors do not exist anymore in grails 8).
 */
class CurrentFabricInterceptor
{
  // runs after UserPreferencesInterceptor (which determines the current fabric)
  int order = HIGHEST_PRECEDENCE + 300

  CurrentFabricInterceptor()
  {
    match(controller: ~/(plan|agents|system|dashboard|model|delta)/)
  }

  boolean before()
  {
    if(!request.fabric)
    {
      if(request.isRestRequest)
        response.sendError(HttpServletResponse.SC_NOT_FOUND, "fabric")
      else
        redirect(controller: 'fabric', action: 'select')
      return false
    }

    return true
  }

  boolean after() { true }

  void afterView() {}
}
