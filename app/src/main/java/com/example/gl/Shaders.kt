package com.example.gl

/**
 * OpenGL ES 3.0 shaders supporting:
 * - Dynamic selectable lighting moods: MORNING | MIST | STORM (smooth uniform interpolation)
 * - Alpha-cutout procedural pine-needle spray texture for ultra-detailed cedar/pine boughs
 * - Tall dark furrowed mossy trunks, crooked bare deadwood limbs, mossy fallen logs & boulders
 * - High-contrast warm sunlit dirt trail + glistening wet shallow stream
 * - Crepuscular god rays, drifting mist droplets & Storm diagonal rain streaks
 * - High-speed radial motion blur, ACES filmic tone map, brush bump tint & crash flash
 */
object Shaders {

    private const val FOG_GLSL = """
        uniform vec3 uFogColor;
        uniform vec3 uSunFogColor;
        uniform float uFogDensity;

        vec3 applyForestFog(vec3 color, vec3 worldPos, vec3 camPos, vec3 sunDir) {
            vec3 toFrag = worldPos - camPos;
            float dist = length(toFrag);
            vec3 viewDir = toFrag / max(dist, 0.0001);
            float fogFactor = 1.0 - exp(-pow(dist * uFogDensity, 1.46));
            float heightMist = exp(-max(worldPos.y + 0.4, 0.0) * 0.12) * 0.34;
            fogFactor = clamp(fogFactor + heightMist * clamp(dist / 68.0, 0.0, 1.0), 0.0, 0.96);

            float sunScatter = pow(max(dot(viewDir, sunDir), 0.0), 4.2);
            vec3 fogCol = mix(uFogColor, uSunFogColor, sunScatter * 0.78);
            return mix(color, fogCol, fogFactor);
        }
    """

    // 1. SKY DOME (Mood-reactive glowing canopy slits & Storm lightning pulse)
    const val SKY_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        uniform mat4 uViewProj;
        uniform vec3 uCamPos;
        out vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            vec4 pos = uViewProj * vec4(aPos + uCamPos, 1.0);
            gl_Position = pos.xyww;
        }
    """

    const val SKY_FRAG = """#version 300 es
        precision highp float;
        in vec3 vDir;
        uniform vec3 uSunDir;
        uniform vec3 uSkyZenith;
        uniform vec3 uSkyHorizon;
        uniform vec3 uSunColor;
        uniform float uLightning;
        out vec4 fragColor;
        void main() {
            vec3 d = normalize(vDir);
            float h = clamp(d.y, 0.0, 1.0);
            vec3 sky = mix(uSkyHorizon, uSkyZenith, smoothstep(0.0, 0.55, h));

            float sunDot = max(dot(d, uSunDir), 0.0);
            float corona = pow(sunDot, 7.0) * 0.60;
            float glow = pow(sunDot, 42.0) * 1.10;
            float disc = smoothstep(0.9960, 0.9988, sunDot) * 2.1;
            sky += uSunColor * (corona + glow + disc);
            sky += vec3(0.75, 0.85, 1.0) * uLightning;

            fragColor = vec4(sky, 1.0);
        }
    """

    // 2. TERRAIN (Warm sunlit dirt trail, deep velvety moss, wet stream pebbles)
    const val TERRAIN_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        uniform mat4 uViewProj;
        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vData;
        void main() {
            vWorldPos = aPos;
            vNormal = normalize(aNormal);
            vData = aUv;
            gl_Position = uViewProj * vec4(aPos, 1.0);
        }
    """

    const val TERRAIN_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vData;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientTint;
        uniform float uWetnessBoost;
        uniform float uTime;
        out vec4 fragColor;

        float hash2(vec2 p) {
            return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
        }
        float vnoise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash2(i);
            float b = hash2(i + vec2(1.0, 0.0));
            float c = hash2(i + vec2(0.0, 1.0));
            float d = hash2(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }
        """ + FOG_GLSL + """

        void main() {
            vec2 p = vWorldPos.xz;
            float n1 = vnoise(p * 0.14);
            float n2 = vnoise(p * 0.62 + 13.7);
            float n3 = vnoise(p * 2.1 + 4.1);
            float tex = n1 * 0.5 + n2 * 0.35 + n3 * 0.15;

            vec3 darkLoam = vec3(0.11, 0.08, 0.05);
            vec3 warmTrail = vec3(0.35, 0.23, 0.12);
            vec3 deepMoss = vec3(0.07, 0.20, 0.07);
            vec3 sunlitMoss = vec3(0.21, 0.40, 0.09);
            vec3 pebbleBed = vec3(0.19, 0.20, 0.17);

            float slope = clamp(vNormal.y, 0.0, 1.0);
            float streamProx = vData.x;
            float underWater = smoothstep(0.22, -0.35, vData.y);

            vec3 moss = mix(deepMoss, sunlitMoss, smoothstep(0.42, 0.85, n2 + n3 * 0.35));
            vec3 ground = mix(darkLoam, moss, smoothstep(0.38, 0.72, slope) * smoothstep(0.20, 0.70, n1 + n2 * 0.3));

            float trailBand = smoothstep(0.16, 0.48, streamProx) * smoothstep(0.88, 0.54, streamProx);
            ground = mix(ground, mix(darkLoam, warmTrail, smoothstep(0.25, 0.75, tex)), trailBand * 0.82);

            vec3 wetBank = mix(pebbleBed * 0.52, vec3(0.10, 0.14, 0.11), n3);
            ground = mix(ground, wetBank, smoothstep(0.58, 0.92, streamProx));
            ground = mix(ground, pebbleBed * 0.65, underWater * 0.82);

            vec2 sway = vec2(sin(uTime * 0.28), cos(uTime * 0.22)) * 0.55;
            float dapple = vnoise((p + sway) * 0.18);
            float sunPool = smoothstep(0.48, 0.78, dapple);

            float ndl = max(dot(vNormal, uSunDir), 0.0);
            vec3 ambient = uAmbientTint * mix(0.65, 1.35, slope);
            vec3 sunLight = uSunColor * ndl * (0.20 + 1.32 * sunPool);

            vec3 viewDir = normalize(uCamPos - vWorldPos);
            vec3 halfVec = normalize(uSunDir + viewDir);
            float wetness = clamp(smoothstep(0.45, 0.95, streamProx) * smoothstep(-0.1, 0.65, vData.y) + uWetnessBoost * 0.65, 0.0, 1.0);
            float spec = pow(max(dot(vNormal, halfVec), 0.0), 32.0) * wetness * 0.52;

            vec3 lit = ground * (ambient + sunLight) + uSunColor * spec;
            lit = applyForestFog(lit, vWorldPos, uCamPos, uSunDir);
            fragColor = vec4(lit, 1.0);
        }
    """

    // 3. SHALLOW STREAM WATER
    const val WATER_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        uniform mat4 uViewProj;
        uniform float uTime;
        out vec3 vWorldPos;
        out vec2 vUv;
        void main() {
            vec3 p = aPos;
            p.y += sin(p.z * 0.55 + uTime * 2.1 + p.x * 0.4) * 0.036;
            vWorldPos = p;
            vUv = aUv;
            gl_Position = uViewProj * vec4(p, 1.0);
        }
    """

    const val WATER_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec2 vUv;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyZenith;
        uniform float uTime;
        out vec4 fragColor;
        """ + FOG_GLSL + """
        void main() {
            vec2 wp = vWorldPos.xz;
            float r1 = sin(wp.x * 1.9 + wp.y * 0.9 + uTime * 2.9) * cos(wp.y * 1.6 - uTime * 2.1);
            float r2 = sin(wp.x * 3.1 - wp.y * 2.2 - uTime * 3.6) * cos(wp.x * 1.8 + wp.y * 2.9 + uTime * 1.7);
            float ripple = (r1 + r2 * 0.6) * 0.5;
            vec3 n = normalize(vec3(ripple * 0.24, 1.0, (r1 - r2) * 0.26));

            vec3 viewDir = normalize(uCamPos - vWorldPos);
            float fresnel = pow(1.0 - max(dot(viewDir, n), 0.0), 3.4);

            vec3 shallowCol = vec3(0.06, 0.24, 0.22);
            vec3 skyRefl = mix(uSkyZenith * 0.72, uSunColor, max(dot(reflect(-viewDir, n), uSunDir), 0.0));
            vec3 col = mix(shallowCol, skyRefl, clamp(fresnel * 0.85 + 0.14, 0.0, 0.92));

            vec3 h = normalize(uSunDir + viewDir);
            float spec = pow(max(dot(n, h), 0.0), 72.0) * 1.55;
            col += uSunColor * spec;

            float edge = abs(vUv.x * 2.0 - 1.0);
            float foamMask = smoothstep(0.76, 0.95, edge + ripple * 0.09);
            col = mix(col, vec3(0.74, 0.85, 0.78), foamMask * 0.36);

            float alpha = clamp(0.62 + fresnel * 0.26 + foamMask * 0.18, 0.0, 0.92) * (1.0 - smoothstep(0.86, 1.0, edge));
            col = applyForestFog(col, vWorldPos, uCamPos, uSunDir);
            fragColor = vec4(col, alpha);
        }
    """

    // 4. INSTANCED FLORA & ROCKS (Supports alpha-cutout procedural pine needle sprays!)
    const val INSTANCED_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstanceMat;
        layout(location = 7) in vec4 aInstanceTint;

        uniform mat4 uViewProj;
        uniform float uTime;
        uniform float uSwayAmount;
        uniform int uSwayMode; // 0 = rigid, 1 = canopy/fern/pine bough sway, 2 = vine bottom sway

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        out vec4 vTint;
        out float vLocalY;

        void main() {
            vec3 localPos = aPos;
            float phase = aInstanceMat[3].x * 0.17 + aInstanceMat[3].z * 0.23;

            if (uSwayMode == 1) {
                float radial = clamp(length(aPos.xz), 0.0, 1.5);
                localPos.y += sin(uTime * 1.45 + phase + radial * 1.4) * uSwayAmount * 0.5 * radial;
                localPos.x += sin(uTime * 1.25 + phase) * uSwayAmount * radial;
                localPos.z += cos(uTime * 1.05 + phase * 1.2) * uSwayAmount * 0.7 * radial;
            } else if (uSwayMode == 2) {
                float w = clamp(-aPos.y, 0.0, 1.0);
                localPos.x += sin(uTime * 1.35 + phase) * uSwayAmount * w * w;
                localPos.z += cos(uTime * 1.05 + phase * 0.8) * uSwayAmount * 0.8 * w * w;
            }

            vec4 worldPos = aInstanceMat * vec4(localPos, 1.0);
            mat3 normalMat = mat3(aInstanceMat);
            vec3 n = vec3(
                dot(normalMat[0], aNormal) / max(dot(normalMat[0], normalMat[0]), 0.0001),
                dot(normalMat[1], aNormal) / max(dot(normalMat[1], normalMat[1]), 0.0001),
                dot(normalMat[2], aNormal) / max(dot(normalMat[2], normalMat[2]), 0.0001)
            );
            if (length(n) < 0.01) n = vec3(0.0, 1.0, 0.0);

            vWorldPos = worldPos.xyz;
            vNormal = normalize(n);
            vUv = aUv;
            vTint = aInstanceTint;
            vLocalY = aPos.y;
            gl_Position = uViewProj * worldPos;
        }
    """

    const val INSTANCED_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec4 vTint;
        in float vLocalY;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientTint;
        uniform float uWetnessBoost;
        uniform sampler2D uFoliageTex;
        uniform int uMaterialMode; // 0 = bark/limbs/logs, 1 = fern/vine, 2 = alpha-cutout pine needle bough, 3 = mossy boulder

        out vec4 fragColor;
        """ + FOG_GLSL + """

        void main() {
            vec3 n = normalize(gl_FrontFacing ? vNormal : -vNormal);
            vec3 viewDir = normalize(uCamPos - vWorldPos);
            vec3 baseColor = vTint.rgb;

            if (uMaterialMode == 2) {
                // Ultra-detailed alpha-tested pine/cedar needle spray texture!
                vec4 tex = texture(uFoliageTex, vUv);
                if (tex.a < 0.36) discard;
                baseColor = tex.rgb * vTint.rgb * 1.15;
            } else if (uMaterialMode == 0) {
                // Deep dark furrowed cedar bark + mossy buttress creep
                float ridge = sin(vUv.x * 46.0 + sin(vUv.y * 9.0) * 1.6) * 0.5 + 0.5;
                float grain = sin(vUv.y * 26.0 + vUv.x * 14.0) * 0.5 + 0.5;
                baseColor *= (0.64 + 0.38 * ridge + 0.14 * grain);
                float baseMoss = smoothstep(0.32, 0.0, vLocalY);
                float topMoss = smoothstep(0.42, 0.88, n.y) * 0.72;
                baseColor = mix(baseColor, vec3(0.11, 0.32, 0.08), clamp(baseMoss * 0.82 + topMoss, 0.0, 0.90));
            } else if (uMaterialMode == 1) {
                float leafVar = 0.74 + 0.42 * sin(vUv.x * 24.0) * cos(vUv.y * 19.0);
                baseColor *= leafVar;
            } else {
                // Velvety moss-capped river boulders
                float topMoss = smoothstep(0.22, 0.74, n.y);
                vec3 mossCap = mix(vec3(0.08, 0.25, 0.07), vec3(0.24, 0.44, 0.10), clamp(n.y, 0.0, 1.0));
                baseColor = mix(baseColor * 0.82, mossCap, topMoss * 0.88);
            }

            float ndl = max(dot(n, uSunDir), 0.0);
            vec3 hemiAmbient = uAmbientTint * mix(0.65, 1.45, n.y * 0.5 + 0.5);
            vec3 sunLight = uSunColor * ndl * (uMaterialMode == 2 ? 1.25 : 1.08);
            vec3 lit = baseColor * (hemiAmbient + sunLight);

            // Wet glistening bark/rock specular highlight during Mist & Storm moods
            if (uMaterialMode == 0 || uMaterialMode == 3) {
                vec3 h = normalize(uSunDir + viewDir);
                float spec = pow(max(dot(n, h), 0.0), 26.0) * uWetnessBoost * 0.38;
                lit += uSunColor * spec;
            }

            // Vivid backlit subsurface scattering through pine needles & ferns
            if (uMaterialMode == 1 || uMaterialMode == 2) {
                float backLight = pow(clamp(dot(viewDir, -uSunDir), 0.0, 1.0), 2.3);
                float rim = pow(1.0 - max(dot(viewDir, n), 0.0), 2.1);
                lit += baseColor * uSunColor * (backLight * 0.85 + rim * 0.24);
            }

            lit = applyForestFog(lit, vWorldPos, uCamPos, uSunDir);
            fragColor = vec4(lit, 1.0);
        }
    """

    // 5. CHECKPOINT RING
    const val RING_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        uniform mat4 uModel;
        uniform mat4 uViewProj;
        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vUv = aUv;
            gl_Position = uViewProj * wp;
        }
    """

    const val RING_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        uniform vec3 uCamPos;
        uniform vec3 uRingColor;
        uniform float uTime;
        uniform float uActive;
        out vec4 fragColor;
        void main() {
            float pulse = 0.85 + 0.15 * sin(uTime * 5.2);
            float stripe = sin((vUv.x * 16.0 - uTime * (uActive > 0.8 ? 4.2 : 1.0)) * 3.14159);
            float chevron = smoothstep(0.15, 0.65, stripe);
            vec3 viewDir = normalize(uCamPos - vWorldPos);
            float rim = pow(1.0 - max(dot(viewDir, normalize(vNormal)), 0.0), 1.6);

            vec3 col = uRingColor * (0.72 + 0.68 * chevron * uActive + 0.5 * rim) * pulse;
            float dist = length(vWorldPos - uCamPos);
            float softFog = exp(-dist * 0.0045);
            col = mix(vec3(0.35, 0.48, 0.45), col, clamp(softFog + 0.46 * uActive, 0.0, 1.0));
            fragColor = vec4(col, 0.96);
        }
    """

    // 6. VOLUMETRIC CREPUSCULAR SUN RAYS (mood-tinted!)
    const val RAY_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstanceMat;
        layout(location = 7) in vec4 aInstanceTint;
        uniform mat4 uViewProj;
        out vec2 vUv;
        out vec4 vTint;
        out vec3 vWorldPos;
        void main() {
            vec4 wp = aInstanceMat * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vUv = aUv;
            vTint = aInstanceTint;
            gl_Position = uViewProj * wp;
        }
    """

    const val RAY_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        in vec4 vTint;
        in vec3 vWorldPos;
        uniform vec3 uCamPos;
        uniform vec3 uRayTint;
        uniform float uRayIntensity;
        uniform float uTime;
        out vec4 fragColor;
        void main() {
            float edgeFade = pow(max(sin(vUv.x * 3.1415926), 0.0), 1.8);
            float vertFade = smoothstep(0.0, 0.25, vUv.y) * smoothstep(1.0, 0.62, vUv.y);
            float shimmer = 0.85 + 0.15 * sin(vUv.y * 9.0 - uTime * 0.9 + vWorldPos.x * 0.2);
            float camDist = length(vWorldPos - uCamPos);
            float nearFade = smoothstep(2.5, 9.0, camDist);
            float farFade = exp(-camDist * 0.008);
            float alpha = vTint.a * edgeFade * vertFade * shimmer * nearFade * farFade * uRayIntensity;
            fragColor = vec4(uRayTint * alpha * 1.45, alpha);
        }
    """

    // 7. FLOATING MIST / POLLEN MOTES
    const val POLLEN_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstanceMat;
        layout(location = 7) in vec4 aInstanceTint;
        uniform mat4 uViewProj;
        uniform float uTime;
        out vec4 vTint;
        void main() {
            vec4 baseCenter = aInstanceMat * vec4(0.0, 0.0, 0.0, 1.0);
            float seed = baseCenter.x * 0.37 + baseCenter.z * 0.51;
            vec3 drift = vec3(
                sin(uTime * 0.55 + seed) * 1.1,
                sin(uTime * 0.42 + seed * 1.7) * 0.7,
                cos(uTime * 0.48 + seed * 0.8) * 1.1
            );
            vec4 wp = aInstanceMat * vec4(aPos, 1.0);
            wp.xyz += drift;
            vTint = aInstanceTint * (0.65 + 0.35 * sin(uTime * 2.1 + seed));
            gl_Position = uViewProj * wp;
        }
    """

    const val POLLEN_FRAG = """#version 300 es
        precision highp float;
        in vec4 vTint;
        out vec4 fragColor;
        void main() {
            fragColor = vec4(vTint.rgb * vTint.a, vTint.a);
        }
    """

    // 8. FALLING RAIN STREAKS (Storm mood — wraps cleanly around camera box!)
    const val RAIN_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstanceMat;
        layout(location = 7) in vec4 aInstanceTint;
        uniform mat4 uViewProj;
        uniform vec3 uCamPos;
        uniform float uTime;
        out vec4 vTint;
        void main() {
            vec3 base = aInstanceMat[3].xyz;
            // Wrap rain box seamlessly around moving drone camera
            vec3 rel = vec3(
                mod(base.x - uCamPos.x + 22.0, 44.0) - 22.0,
                mod(base.y - uTime * 24.0 - uCamPos.y + 13.0, 26.0) - 13.0,
                mod(base.z - uCamPos.z + 22.0, 44.0) - 22.0
            );
            vec3 worldP = uCamPos + rel + (mat3(aInstanceMat) * aPos);
            vTint = aInstanceTint;
            gl_Position = uViewProj * vec4(worldP, 1.0);
        }
    """

    const val RAIN_FRAG = """#version 300 es
        precision highp float;
        in vec4 vTint;
        uniform float uRainAlpha;
        out vec4 fragColor;
        void main() {
            float a = vTint.a * uRainAlpha;
            if (a < 0.01) discard;
            fragColor = vec4(vTint.rgb, a);
        }
    """

    // 9. POST-PROCESS: High-Speed Radial Motion Blur + Filmic ACES + Brush/Crash Flash
    const val POST_VERT = """#version 300 es
        layout(location = 0) in vec2 aPos;
        out vec2 vUv;
        void main() {
            vUv = aPos * 0.5 + 0.5;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    const val POST_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        uniform sampler2D uSceneTex;
        uniform float uBlurAmount;
        uniform float uCrashFlash;
        uniform float uBrushFlash;
        uniform float uRingFlash;
        out vec4 fragColor;

        vec3 acesFilm(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec2 dir = vUv - vec2(0.5);
            float dist = length(dir);

            vec3 col;
            if (uBlurAmount > 0.015) {
                float strength = uBlurAmount * 0.032 * smoothstep(0.14, 0.72, dist);
                vec3 acc = vec3(0.0);
                vec2 caOff = dir * uBlurAmount * 0.0055;
                acc.r += texture(uSceneTex, vUv + caOff).r;
                acc.g += texture(uSceneTex, vUv).g;
                acc.b += texture(uSceneTex, vUv - caOff).b;
                for (int i = 1; i <= 5; i++) {
                    float t = float(i) / 5.0;
                    acc += texture(uSceneTex, vUv - dir * strength * t).rgb;
                }
                col = acc / 6.0;
            } else {
                col = texture(uSceneTex, vUv).rgb;
            }

            col = acesFilm(col * 1.46);
            float vig = 1.0 - smoothstep(0.44, 0.96, dist) * (0.24 + 0.24 * uBlurAmount);
            col *= vig;

            if (uBrushFlash > 0.001) {
                col = mix(col, vec3(0.96, 0.68, 0.16), uBrushFlash * 0.22 * dist * 1.6);
            }
            if (uCrashFlash > 0.001) {
                col = mix(col, vec3(0.95, 0.16, 0.14), uCrashFlash * (0.28 + 0.45 * dist));
            }
            if (uRingFlash > 0.001) {
                col = mix(col, vec3(0.32, 0.98, 0.62), uRingFlash * 0.16 * (1.0 - dist * 0.4));
            }

            col = pow(max(col, 0.0), vec3(1.0 / 1.16));
            fragColor = vec4(col, 1.0);
        }
    """
}
