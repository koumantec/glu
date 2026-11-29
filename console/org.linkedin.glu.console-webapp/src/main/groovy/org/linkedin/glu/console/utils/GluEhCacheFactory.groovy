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

package org.linkedin.glu.console.utils

import net.sf.ehcache.Cache
import net.sf.ehcache.CacheManager

/**
 * Replaces the spring EhCacheFactoryBean (ehcache 2 support has been removed from spring 6)
 */
class GluEhCacheFactory
{
  static Cache createCache(CacheManager cacheManager, String name, long timeToIdleSeconds)
  {
    Cache cache = cacheManager.getCache(name)
    if(cache == null)
    {
      // name, maxElementsInMemory, overflowToDisk, eternal, timeToLive, timeToIdle
      cache = new Cache(name, 10000, false, false, 0, timeToIdleSeconds)
      cacheManager.addCache(cache)
    }
    return cache
  }
}
