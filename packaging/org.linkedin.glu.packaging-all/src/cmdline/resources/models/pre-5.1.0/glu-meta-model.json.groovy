/*
 * Copyright (c) 2013 Yan Pujante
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

/**
 * The purpose of this model is to generate the same distributions that were bundled with glu
 * prior to 5.1.0
 */

metaModelVersion = '1.0.0'

def fabric = 'glu-dev-1'

def zooKeeperVersion = '@zookeeper.version@'

def keys = [
  agentKeyStore: [
    uri: 'agent.keystore',
    checksum: 'sha256:9a2589d252203e4a16885e2dd665272cb384195ada8ed9ec8d57576eaad3dcda',
    storePassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD',
    keyPassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD'
  ],

  agentTrustStore: [
    uri: 'agent.truststore',
    checksum: 'sha256:7c86b5c74b139de81e72acc08783f6f441fccf5684a0477823403f84bd21e06f',
    storePassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD',
    keyPassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD'
  ],

  consoleKeyStore: [
    uri: 'console.keystore',
    checksum: 'sha256:a97c084c949a1c35c7ecfd4ced8467da94d297add7d561ccd064ed9c4d8a1ddb',
    storePassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD',
    keyPassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD'
  ],

  consoleTrustStore: [
    uri: 'console.truststore',
    checksum: 'sha256:47f027759aad9b73779c4c3832c05a43712e3dcb66eb1f8742bc30f588ee327f',
    storePassword: '{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD',
  ],
]

fabrics[fabric] = [
  keys: keys,
  console: 'default',
  zooKeeperCluster: 'default'
]

agents << [
  host: 'localhost'
]

consoles << [
  host: 'localhost',
  plugins: [
    [
      fqcn: 'org.linkedin.glu.orchestration.engine.plugins.builtin.StreamFileContentPlugin'
    ]
  ],
  configTokens: [
    'console.bootstrap.fabrics': 'console.bootstrap.fabrics = []'
  ]
]

zooKeeperClusters << [
  name: 'default',
  zooKeepers: [
    [
      version: zooKeeperVersion,
      host: '127.0.0.1'
    ]
  ],
]
