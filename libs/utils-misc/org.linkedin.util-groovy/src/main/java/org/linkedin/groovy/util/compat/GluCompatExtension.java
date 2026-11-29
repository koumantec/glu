/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2011-2015 Yan Pujante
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

package org.linkedin.groovy.util.compat;

import java.io.File;

/**
 * Groovy extension module restoring, for glu code and glu scripts, the groovy truth semantic that
 * glu has always relied on.
 *
 * <p>Since groovy 6, a {@link File} is <code>true</code> only if it exists (see
 * <code>ResourceGroovyMethods.asBoolean(File)</code>). glu (and the glu scripts written by users)
 * use <code>if(file)</code> as a null check everywhere (for example
 * <code>FileSystemImpl.toResource</code>), so the previous semantic (non <code>null</code> means
 * <code>true</code>) is restored. User extension modules take precedence over the groovy ones.
 */
public class GluCompatExtension
{
  /**
   * @return <code>true</code> if the file is not <code>null</code> (pre groovy 6 behavior)
   */
  public static boolean asBoolean(File self)
  {
    return self != null;
  }
}
