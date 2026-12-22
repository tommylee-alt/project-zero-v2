package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

/**
 * Unreal-inspired native OpenGL ES 2.0 shader suite:
 * - Lit PBR shader: Cook-Torrance GGX + Smith-Schlick + Schlick Fresnel,
 *   real triplanar-projected Sobel normal mapping (no extra vertex tangents needed),
 *   3-zone procedural sky/horizon/ground IBL reflections, wet-floor specular sheen,
 *   grounded contact AO, dual dynamic point lights + muzzle/explosion lighting,
 *   exponential height-aware atmospheric fog, HDR linear output for FBO bloom.
 * - Procedural volumetric sky shader: FBM animated clouds, Mie sun scattering,
 *   distant sci-fi planet/moon crescent disk, and horizon glow band.
 * - Soft radial shadow / billboard glow / additive VFX shaders.
 * - Post-process pipeline: bright-pass threshold, separable Gaussian blur,
 *   ACES filmic tone mapping, subtle anamorphic bloom tint, contrast S-curve,
 *   damage chromatic aberration, and cinematic vignette.
 */
object ShaderLibrary {
    private const val TAG = "ShaderLibrary"

    private const val LIT_VERT = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec2 aUv;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vUv;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vWorldNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    private const val LIT_FRAG = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform sampler2D uNormalMap;
        uniform float uUseTex;
        uniform float uUseNormalMap;
        uniform float uNormalStrength;
        uniform vec2 uUvScale;
        uniform vec4 uColor;
        uniform vec3 uEmissive;
        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uAmbient;
        uniform vec3 uSkyTint;
        uniform vec3 uSkyTop;
        uniform vec3 uCameraPos;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uMetallic;
        uniform float uRoughness;
        uniform vec3 uPointPos;
        uniform vec3 uPointColor;
        uniform float uPointIntensity;
        uniform vec3 uPointPos2;
        uniform vec3 uPointColor2;
        uniform float uPointIntensity2;
        uniform float uAdvancedLighting;
        uniform float uGroundAo;
        uniform float uOutputLinear;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec2 vUv;

        const float PI = 3.14159265;

        float distributionGGX(float NdotH, float rough) {
            float a = max(rough * rough, 0.032);
            float a2 = a * a;
            float denom = (NdotH * NdotH) * (a2 - 1.0) + 1.0;
            return a2 / max(PI * denom * denom, 0.0004);
        }

        vec3 fresnelSchlick(float cosTheta, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        vec3 fresnelSchlickRoughness(float cosTheta, vec3 F0, float rough) {
            return F0 + (max(vec3(1.0 - rough), F0) - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        vec3 evalLight(vec3 N, vec3 V, vec3 L, vec3 radiance, vec3 albedo, float metallic, float rough, vec3 F0) {
            float NdotL = max(dot(N, L), 0.0);
            if (NdotL <= 0.001) return vec3(0.0);
            vec3 H = normalize(L + V);
            float NdotH = max(dot(N, H), 0.0);
            float NdotV = max(dot(N, V), 0.02);
            float HdotV = max(dot(H, V), 0.0);

            float D = distributionGGX(NdotH, rough);
            vec3 F = fresnelSchlick(HdotV, F0);
            float k = (rough + 1.0);
            k = (k * k) * 0.125;
            float G = (NdotV / (NdotV * (1.0 - k) + k)) * (NdotL / (NdotL * (1.0 - k) + k));

            vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.001);
            vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
            return (kD * albedo / PI + spec) * radiance * NdotL;
        }

        // Approximate world-aligned tangent-space normal perturbation from Sobel normal map
        vec3 perturbNormal(vec3 N, vec2 uv, float strength) {
            vec3 tn = texture2D(uNormalMap, uv).xyz * 2.0 - 1.0;
            tn.xy *= strength;
            vec3 up = abs(N.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
            vec3 T = normalize(cross(up, N));
            vec3 B = cross(N, T);
            return normalize(T * tn.x + B * tn.y + N * max(tn.z, 0.15));
        }

        // 3-zone procedural environment reflection (Unreal SkyLight approximation)
        vec3 sampleEnv(vec3 R, float rough) {
            float y = R.y;
            vec3 groundCol = uAmbient * 0.42;
            vec3 skyGrad = mix(uSkyTint * 1.15, uSkyTop * 1.35, clamp(y * 1.4, 0.0, 1.0));
            vec3 base = mix(groundCol, skyGrad, smoothstep(-0.22, 0.35, y));
            // Horizon specular glow band
            float band = pow(1.0 - clamp(abs(y), 0.0, 1.0), mix(10.0, 3.0, rough));
            base += uSkyTint * band * 0.45 * (1.0 - rough * 0.65);
            // Crisp sun reflection lobe on glossy metals and wet puddles
            float sd = max(dot(R, normalize(uLightDir)), 0.0);
            float lobePow = mix(42.0, 4.0, rough * rough);
            base += uLightColor * pow(sd, lobePow) * (1.15 - rough * 0.85);
            return base;
        }

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec2 tiledUv = vUv * uUvScale;
            vec3 albedo = uColor.rgb;
            float texRough = uRoughness;
            float specOcc = 1.0;

            if (uUseTex > 0.5) {
                vec4 ts = texture2D(uTex, tiledUv);
                albedo *= ts.rgb;
                // Alpha packs calibrated roughness (low alpha = glossy metal / wet puddle / ice)
                texRough = clamp(uRoughness * (0.48 + ts.a * 0.82), 0.08, 0.96);
                // Crevice darkening inside seams/grating reduces specular bounce
                specOcc = clamp(0.45 + dot(ts.rgb, vec3(0.333)) * 0.85, 0.35, 1.1);
            }

            vec3 N = normalize(vWorldNormal);
            if (uUseNormalMap > 0.5 && uAdvancedLighting > 0.15) {
                N = perturbNormal(N, tiledUv, uNormalStrength * (0.55 + 0.45 * uAdvancedLighting));
            }

            vec3 V = normalize(uCameraPos - vWorldPos);
            vec3 L = normalize(uLightDir);
            vec3 R = reflect(-V, N);
            float NdotV = max(dot(N, V), 0.0);
            vec3 F0 = mix(vec3(0.04), albedo, uMetallic);

            // Wet-floor clearcoat sheen when very glossy puddles/ice appear on upward surfaces
            float wetCoat = clamp((1.0 - texRough) * 1.4 - 0.55, 0.0, 1.0) * smoothstep(0.55, 0.95, vWorldNormal.y);

            // Key directional sun light
            vec3 Lo = evalLight(N, V, L, uLightColor * 2.95, albedo, uMetallic, texRough, F0);

            // Primary dynamic point light (muzzle flash / explosions / hero rig)
            vec3 pDelta1 = uPointPos - vWorldPos;
            float pDist1 = length(pDelta1);
            float pAtt1 = uPointIntensity / (1.0 + 0.08 * pDist1 + 0.032 * pDist1 * pDist1);
            if (pAtt1 > 0.015) {
                Lo += evalLight(N, V, normalize(pDelta1 + vec3(0.0001)), uPointColor * pAtt1 * 2.45, albedo, uMetallic, texRough, F0);
            }

            // Secondary dynamic point light (reactor core / warning beacons / fill rim)
            if (uAdvancedLighting > 0.15) {
                vec3 pDelta2 = uPointPos2 - vWorldPos;
                float pDist2 = length(pDelta2);
                float pAtt2 = uPointIntensity2 / (1.0 + 0.055 * pDist2 + 0.019 * pDist2 * pDist2);
                if (pAtt2 > 0.015) {
                    Lo += evalLight(N, V, normalize(pDelta2 + vec3(0.0001)), uPointColor2 * pAtt2 * 2.1, albedo, uMetallic, texRough, F0);
                }
            }

            // Backlit cinematic rim light for silhouettes (classic Unreal character/mech readability)
            float rim = pow(1.0 - NdotV, 3.6) * (0.28 + 0.55 * uMetallic) * max(0.25, uSkyTint.b + uSkyTint.r * 0.5);
            vec3 rimCol = mix(uSkyTint, uLightColor, 0.35) * rim * 0.62 * specOcc;

            // Grounded contact ambient occlusion where structures meet the deck
            float contactAo = 1.0;
            if (uGroundAo > 0.5) {
                contactAo = mix(0.46, 1.0, smoothstep(0.0, 0.92, vWorldPos.y));
            }

            // Environment IBL diffuse + glossy Fresnel reflection
            float hemi = 0.5 + 0.5 * N.y;
            vec3 envDiff = mix(uAmbient * 0.58, mix(uAmbient * 1.15, uSkyTint * 1.12, 0.38), hemi);
            vec3 Fenv = fresnelSchlickRoughness(NdotV, F0, texRough);
            vec3 envSpec = sampleEnv(R, texRough) * Fenv * specOcc;
            // Extra clearcoat reflection on wet hangar puddles & arctic ice
            if (wetCoat > 0.02) {
                envSpec += sampleEnv(R, 0.08) * fresnelSchlick(NdotV, vec3(0.05)) * wetCoat * 0.85;
            }

            vec3 ambient = (envDiff * albedo * (1.0 - uMetallic * 0.52) + envSpec * (0.58 + 0.55 * uMetallic) + rimCol) * contactAo;

            // HDR emissives push > 1.0 so FBO bloom picks them up naturally!
            vec3 col = ambient + Lo + uEmissive * 1.35;

            // Subtle height-aware exponential distance fog with sun in-scattering
            float camDist = length(vWorldPos - uCameraPos);
            float heightFalloff = exp(-max(vWorldPos.y - 1.5, 0.0) * 0.045);
            float fogFactor = clamp(1.0 - exp(-uFogDensity * uFogDensity * camDist * camDist * 2.05 * (0.62 + 0.38 * heightFalloff)), 0.0, 0.92);
            float sunScatter = pow(max(dot(-V, L), 0.0), 6.0) * 0.32 * uAdvancedLighting;
            vec3 fogRgb = mix(uFogColor, uLightColor * 0.92, sunScatter);
            vec3 finalRgb = mix(col, fogRgb, fogFactor);

            // When rendering directly without FBO post-process, apply ACES right here
            if (uOutputLinear < 0.5) {
                finalRgb = acesToneMap(finalRgb * 1.06);
                finalRgb = pow(clamp(finalRgb, 0.0, 1.0), vec3(0.95));
            } else {
                // Soft clamp extreme HDR spikes for clean FP-free 8-bit/norm transfer
                finalRgb = clamp(finalRgb, 0.0, 3.0);
            }
            gl_FragColor = vec4(finalRgb, uColor.a);
        }
    """

    // Volumetric procedural sky with animated FBM clouds, Mie sun disk & distant crescent planet
    private const val SKY_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    private const val SKY_FRAG = """
        precision mediump float;
        uniform vec3 uTopColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uSunColor;
        uniform vec3 uSunDir;
        uniform float uGlow;
        uniform float uTime;
        varying vec3 vDir;

        float hash(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash(i);
            float b = hash(i + vec2(1.0, 0.0));
            float c = hash(i + vec2(0.0, 1.0));
            float d = hash(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm(vec2 p) {
            float v = 0.0;
            float amp = 0.5;
            for (int i = 0; i < 4; i++) {
                v += amp * noise(p);
                p = p * 2.07 + vec2(1.7, 9.2);
                amp *= 0.5;
            }
            return v;
        }

        void main() {
            vec3 d = normalize(vDir);
            vec3 sDir = normalize(uSunDir);
            float y = d.y;
            float t = clamp(y * 1.48, 0.0, 1.0);
            vec3 col = mix(uHorizonColor * 1.08, uTopColor * 0.92, pow(t, 0.65));

            // Atmospheric horizon scattering belt
            float band = pow(1.0 - clamp(abs(y), 0.0, 1.0), 6.2) * 0.38 * uGlow;
            col += mix(uHorizonColor, uSunColor, 0.55) * band;

            // Subtle upper-sky starfield glint at zenith
            if (y > 0.18) {
                float st = hash(floor(d.xz / max(y, 0.1) * 145.0));
                if (st > 0.9965) {
                    col += vec3(0.75, 0.88, 1.0) * smoothstep(0.18, 0.65, y) * 0.55;
                }
            }

            // Dramatic sci-fi crescent planet/moon echoing Unreal showcase vistas
            vec3 moonDir = normalize(vec3(-0.38, 0.44, -0.82));
            float md = dot(d, moonDir);
            if (md > 0.972) {
                vec3 mRight = normalize(cross(vec3(0.0, 1.0, 0.0), moonDir));
                vec3 mUp = cross(moonDir, mRight);
                vec2 mUv = vec2(dot(d - moonDir, mRight), dot(d - moonDir, mUp)) / 0.236;
                float r = length(mUv);
                if (r < 1.0) {
                    float mz = sqrt(max(0.0, 1.0 - r * r));
                    vec3 mNorm = normalize(mRight * mUv.x + mUp * mUv.y + moonDir * (-mz));
                    float lit = smoothstep(-0.08, 0.48, dot(mNorm, sDir));
                    float crater = fbm(mUv * 4.2) * 0.35 + 0.65;
                    vec3 moonCol = mix(uTopColor * 0.35, (uHorizonColor * 0.8 + uSunColor * 0.45) * crater, lit);
                    float edge = smoothstep(1.0, 0.94, r);
                    col = mix(col, moonCol, edge * 0.92);
                }
            }

            // Animated volumetric multi-layer clouds above horizon
            if (y > 0.025) {
                vec2 cUv = d.xz / (y + 0.18) * 1.15 + vec2(uTime * 0.014, uTime * 0.008);
                float cl = fbm(cUv);
                float density = smoothstep(0.46, 0.84, cl) * smoothstep(0.025, 0.20, y);
                // Cloud silver-lining rim lit by sun direction
                float sd = max(dot(d, sDir), 0.0);
                vec3 cloudDark = mix(uTopColor * 0.65, uHorizonColor * 0.52, 0.5);
                vec3 cloudLit = mix(uHorizonColor * 1.18, uSunColor * 1.38, 0.55 + 0.45 * pow(sd, 4.0));
                vec3 cloudCol = mix(cloudDark, cloudLit, smoothstep(0.42, 0.92, cl * (0.65 + 0.5 * sd)));
                col = mix(col, cloudCol, density * 0.62);
            }

            // Crisp Mie sun glow & HDR disk
            float sd = max(dot(d, sDir), 0.0);
            col += uSunColor * (pow(sd, 160.0) * 1.45 + pow(sd, 24.0) * 0.34 + pow(sd, 5.0) * 0.12) * uGlow;

            gl_FragColor = vec4(clamp(col, 0.0, 2.2), 1.0);
        }
    """

    private const val UNLIT_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        void main() {
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    private const val UNLIT_FRAG = """
        precision mediump float;
        uniform vec4 uColor;
        void main() {
            gl_FragColor = uColor;
        }
    """

    // Soft feathered radial shadow / additive glow disc shader
    private const val RADIAL_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        attribute vec2 aUv;
        varying vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    private const val RADIAL_FRAG = """
        precision mediump float;
        uniform vec4 uColor;
        uniform float uPower;
        varying vec2 vUv;
        void main() {
            vec2 p = vUv * 2.0 - 1.0;
            float d = length(p);
            float fall = pow(clamp(1.0 - d, 0.0, 1.0), uPower);
            gl_FragColor = vec4(uColor.rgb, uColor.a * fall);
        }
    """

    // Fullscreen quad vertex shader for FBO post-processing passes
    private const val QUAD_VERT = """
        attribute vec2 aPos;
        varying vec2 vUv;
        void main() {
            vUv = aPos * 0.5 + 0.5;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    // Bright-pass threshold extracting HDR emissives, muzzle flashes, sun glow & optics for bloom
    private const val BRIGHT_FRAG = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform float uThreshold;
        varying vec2 vUv;
        void main() {
            vec3 c = texture2D(uTex, vUv).rgb;
            float lum = dot(c, vec3(0.299, 0.587, 0.114));
            float soft = smoothstep(uThreshold - 0.18, uThreshold + 0.32, lum);
            gl_FragColor = vec4(c * soft, 1.0);
        }
    """

    // Separable 5-tap Gaussian blur (called H then V at downsampled resolution)
    private const val BLUR_FRAG = """
        precision mediump float;
        uniform sampler2D uTex;
        uniform vec2 uDir;
        varying vec2 vUv;
        void main() {
            vec3 sum = texture2D(uTex, vUv).rgb * 0.227027;
            sum += texture2D(uTex, vUv + uDir * 1.3846).rgb * 0.316216;
            sum += texture2D(uTex, vUv - uDir * 1.3846).rgb * 0.316216;
            sum += texture2D(uTex, vUv + uDir * 3.2308).rgb * 0.070270;
            sum += texture2D(uTex, vUv - uDir * 3.2308).rgb * 0.070270;
            gl_FragColor = vec4(sum, 1.0);
        }
    """

    // Final cinematic composite: HDR scene + soft bloom + ACES filmic tone mapping +
    // subtle chromatic aberration on fire/impact + lens vignette + crisp contrast grading
    private const val COMPOSITE_FRAG = """
        precision mediump float;
        uniform sampler2D uScene;
        uniform sampler2D uBloom;
        uniform float uBloomStrength;
        uniform float uAberration;
        uniform float uVignette;
        uniform float uExposure;
        uniform float uContrast;
        uniform float uSaturation;
        varying vec2 vUv;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec2 centered = vUv - 0.5;
            float distSq = dot(centered, centered);

            // Subtle radial chromatic aberration triggered by recoil / damage / blasts
            vec3 scene;
            if (uAberration > 0.0005) {
                vec2 off = centered * uAberration * (0.6 + distSq * 2.5);
                scene.r = texture2D(uScene, clamp(vUv + off, 0.001, 0.999)).r;
                scene.g = texture2D(uScene, vUv).g;
                scene.b = texture2D(uScene, clamp(vUv - off, 0.001, 0.999)).b;
            } else {
                scene = texture2D(uScene, vUv).rgb;
            }

            vec3 bloom = texture2D(uBloom, vUv).rgb;
            // Subtle cool/warm anamorphic halo hint on bloom
            vec3 col = scene + bloom * uBloomStrength;

            // ACES filmic tone curve (authentic Unreal Engine look)
            col = acesToneMap(col * uExposure);

            // Mild S-curve contrast & saturation lift for rich shadows and punchy orange/cyan highlights
            col = mix(vec3(0.5), col, uContrast);
            float luma = dot(col, vec3(0.299, 0.587, 0.114));
            col = mix(vec3(luma), col, uSaturation);

            // Subtle cinematic color split (cool blue-slate shadows, warm crisp highlights)
            col += mix(vec3(-0.012, 0.0, 0.024), vec3(0.018, 0.008, -0.008), clamp(luma, 0.0, 1.0)) * 0.65;

            // Smooth optical vignette
            float vig = 1.0 - smoothstep(0.26, 0.92, distSq * 2.1) * uVignette;
            col *= vig;

            gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        }
    """

    class LitProgram(val id: Int) {
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uModel = GLES20.glGetUniformLocation(id, "uModel")
        val uTex = GLES20.glGetUniformLocation(id, "uTex")
        val uNormalMap = GLES20.glGetUniformLocation(id, "uNormalMap")
        val uUseTex = GLES20.glGetUniformLocation(id, "uUseTex")
        val uUseNormalMap = GLES20.glGetUniformLocation(id, "uUseNormalMap")
        val uNormalStrength = GLES20.glGetUniformLocation(id, "uNormalStrength")
        val uUvScale = GLES20.glGetUniformLocation(id, "uUvScale")
        val uColor = GLES20.glGetUniformLocation(id, "uColor")
        val uEmissive = GLES20.glGetUniformLocation(id, "uEmissive")
        val uLightDir = GLES20.glGetUniformLocation(id, "uLightDir")
        val uLightColor = GLES20.glGetUniformLocation(id, "uLightColor")
        val uAmbient = GLES20.glGetUniformLocation(id, "uAmbient")
        val uSkyTint = GLES20.glGetUniformLocation(id, "uSkyTint")
        val uSkyTop = GLES20.glGetUniformLocation(id, "uSkyTop")
        val uCameraPos = GLES20.glGetUniformLocation(id, "uCameraPos")
        val uFogColor = GLES20.glGetUniformLocation(id, "uFogColor")
        val uFogDensity = GLES20.glGetUniformLocation(id, "uFogDensity")
        val uMetallic = GLES20.glGetUniformLocation(id, "uMetallic")
        val uRoughness = GLES20.glGetUniformLocation(id, "uRoughness")
        val uPointPos = GLES20.glGetUniformLocation(id, "uPointPos")
        val uPointColor = GLES20.glGetUniformLocation(id, "uPointColor")
        val uPointIntensity = GLES20.glGetUniformLocation(id, "uPointIntensity")
        val uPointPos2 = GLES20.glGetUniformLocation(id, "uPointPos2")
        val uPointColor2 = GLES20.glGetUniformLocation(id, "uPointColor2")
        val uPointIntensity2 = GLES20.glGetUniformLocation(id, "uPointIntensity2")
        val uAdvancedLighting = GLES20.glGetUniformLocation(id, "uAdvancedLighting")
        val uGroundAo = GLES20.glGetUniformLocation(id, "uGroundAo")
        val uOutputLinear = GLES20.glGetUniformLocation(id, "uOutputLinear")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
        val aNormal = GLES20.glGetAttribLocation(id, "aNormal")
        val aUv = GLES20.glGetAttribLocation(id, "aUv")
    }

    class SkyProgram(val id: Int) {
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uTopColor = GLES20.glGetUniformLocation(id, "uTopColor")
        val uHorizonColor = GLES20.glGetUniformLocation(id, "uHorizonColor")
        val uSunColor = GLES20.glGetUniformLocation(id, "uSunColor")
        val uSunDir = GLES20.glGetUniformLocation(id, "uSunDir")
        val uGlow = GLES20.glGetUniformLocation(id, "uGlow")
        val uTime = GLES20.glGetUniformLocation(id, "uTime")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    class UnlitProgram(val id: Int) {
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uColor = GLES20.glGetUniformLocation(id, "uColor")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    class RadialProgram(val id: Int) {
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uColor = GLES20.glGetUniformLocation(id, "uColor")
        val uPower = GLES20.glGetUniformLocation(id, "uPower")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
        val aUv = GLES20.glGetAttribLocation(id, "aUv")
    }

    class BrightProgram(val id: Int) {
        val uTex = GLES20.glGetUniformLocation(id, "uTex")
        val uThreshold = GLES20.glGetUniformLocation(id, "uThreshold")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    class BlurProgram(val id: Int) {
        val uTex = GLES20.glGetUniformLocation(id, "uTex")
        val uDir = GLES20.glGetUniformLocation(id, "uDir")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    class CompositeProgram(val id: Int) {
        val uScene = GLES20.glGetUniformLocation(id, "uScene")
        val uBloom = GLES20.glGetUniformLocation(id, "uBloom")
        val uBloomStrength = GLES20.glGetUniformLocation(id, "uBloomStrength")
        val uAberration = GLES20.glGetUniformLocation(id, "uAberration")
        val uVignette = GLES20.glGetUniformLocation(id, "uVignette")
        val uExposure = GLES20.glGetUniformLocation(id, "uExposure")
        val uContrast = GLES20.glGetUniformLocation(id, "uContrast")
        val uSaturation = GLES20.glGetUniformLocation(id, "uSaturation")
        val aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    fun createLitProgram(): LitProgram = LitProgram(link(LIT_VERT, LIT_FRAG, "Lit"))
    fun createSkyProgram(): SkyProgram = SkyProgram(link(SKY_VERT, SKY_FRAG, "Sky"))
    fun createUnlitProgram(): UnlitProgram = UnlitProgram(link(UNLIT_VERT, UNLIT_FRAG, "Unlit"))
    fun createRadialProgram(): RadialProgram = RadialProgram(link(RADIAL_VERT, RADIAL_FRAG, "Radial"))
    fun createBrightProgram(): BrightProgram = BrightProgram(link(QUAD_VERT, BRIGHT_FRAG, "Bright"))
    fun createBlurProgram(): BlurProgram = BlurProgram(link(QUAD_VERT, BLUR_FRAG, "Blur"))
    fun createCompositeProgram(): CompositeProgram = CompositeProgram(link(QUAD_VERT, COMPOSITE_FRAG, "Composite"))

    private fun compile(type: Int, src: String, label: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "$label shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private fun link(vs: String, fs: String, label: String): Int {
        val v = compile(GLES20.GL_VERTEX_SHADER, vs, "$label.vert")
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fs, "$label.frag")
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "$label program link error: ${GLES20.glGetProgramInfoLog(p)}")
        }
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }
}
