Magnesium is free software under the GNU Affero General Public License 3.0 (AGPL-3.0.txt), without any warranty.
Source code: https://github.com/M1nut1/Magnesium

The parts listed below come from other projects and keep the license written next to them.

Magnesium's shader engine is based on other people's free software. Thank you!

Oculus 1.8.0 by Asek3 and contributors, a Forge port of Iris by coderbot, IMS212 and contributors
  https://github.com/Asek3/Oculus   https://github.com/IrisShaders/Iris
  License: GNU LGPL 3.0 (LGPL-3.0.txt, GPL-3.0.txt)
  Where: dev.magnesium.shaders, dev.magnesium.mixin.shaders, dev.magnesium.glsl, assets/iris
  Changed for Magnesium: packages renamed, no Sodium/Embeddium, Magnesium's own terrain and shadow lists.
  These parts of Magnesium, changes included, are also under the GNU LGPL 3.0.
  Source: src/main/java and shaders-glsl in the repository above.

glsl-transformer by douira
  https://github.com/IrisShaders/glsl-transformer
  License: GNU AGPL 3.0 (AGPL-3.0.txt)
  Where: dev.magnesium.lib.douira (package renamed, otherwise unchanged; the build that comes with Oculus 1.8.0)

AMD FidelityFX Super Resolution 1.0 - MIT License - https://github.com/GPUOpen-Effects/FidelityFX-FSR
  Copyright (c) 2021 Advanced Micro Devices, Inc. All rights reserved.
  Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation
  files, to deal in the Software without restriction, including the rights to use, copy, modify, merge, publish, distribute,
  sublicense, and/or sell copies of the Software, provided that this notice is included in all copies or substantial
  portions. THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND.
  Where: assets/magnesium_mod/scale (rewritten for Magnesium)

ANTLR 4 runtime - BSD 3-Clause (ANTLR-BSD-3-Clause.txt) - https://www.antlr.org
  Where: dev.magnesium.lib.antlr
JCPP - Apache License 2.0 (Apache-2.0.txt) - https://github.com/shevek/jcpp
  Where: dev.magnesium.lib.anarres
Apache Commons Collections 4 - Apache License 2.0 (Apache-2.0.txt) - https://commons.apache.org
  Where: dev.magnesium.lib.collections4
ithaka digraph by Christoph Beck - Apache License 2.0 (Apache-2.0.txt)
  Where: dev.magnesium.lib.odysseus

Video settings screen: layout, sizes and option texts based on
  Sodium by JellySquid and contributors (LGPL-3.0 versions) - https://github.com/CaffeineMC/sodium
  Embeddium by embeddedt and contributors - GNU LGPL 3.0 - https://github.com/embeddedt/embeddium
  Where: dev.magnesium.client.options
Detail, particle and animation switches: list, texts and translations based on
  Sodium Extra by FlashyReese and contributors - GNU LGPL 3.0 - https://github.com/FlashyReese/sodium-extra-fabric
  Where: dev.magnesium.client.options, dev.magnesium.mixin.client.extras, assets/magnesium_mod/lang
  These parts of Magnesium, changes included, are also under the GNU LGPL 3.0.

OptiFine resource pack support (custom entity models, random and glowing entity textures):
Entity Model Features 3.3.17 and Entity Texture Features 7.2.11 by Traben and contributors
  https://github.com/Traben-0/Entity_Model_Features   https://github.com/Traben-0/Entity_Texture_Features
  License: GNU LGPL 3.0 (LGPL-3.0.txt, GPL-3.0.txt)
  Where: dev.magnesium.emf, dev.magnesium.etf, dev.magnesium.mixin.emf, dev.magnesium.mixin.etf,
         assets/entity_model_features, assets/entity_texture_features
  Changed for Magnesium: prepared for Minecraft 1.20.1 Forge, packages renamed, no compatibility parts for
  other mods, runs inside Magnesium (off when EMF, ETF or OptiFine are installed).
  These parts of Magnesium, changes included, are also under the GNU LGPL 3.0.

MixinExtras by LlamaLad7 - MIT License - https://github.com/LlamaLad7/MixinExtras
  Where: META-INF/jarjar (unchanged, with its own license)
