#version 330 core

uniform sampler2D DiffuseSampler0;
uniform sampler2D DiffuseDepthSampler;

uniform float uTime;
uniform float uDesaturation;
uniform float uVignette;
uniform float uGlitchTear;
uniform float uChromaticSplit;
uniform float uStrobeInvert;
uniform float uWhiteoutFog;
uniform float uBetaWarmth;
uniform float uFlashGuard;

in vec2 texCoord;
out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec2 uv = texCoord;

    // 1. Horizontal Broken-Script / Whiteout scanline tear
    if (uGlitchTear > 0.001) {
        float band = floor(uv.y * 42.0);
        float rnd = hash12(vec2(band, floor(uTime * 18.0)));
        if (rnd > (1.0 - uGlitchTear * 0.45)) {
            float shift = (hash12(vec2(band + 7.1, floor(uTime * 24.0))) - 0.5) * 0.14 * uGlitchTear;
            uv.x = fract(uv.x + shift);
        }
    }

    // 2. RGB Chromatic split
    vec3 col;
    if (uChromaticSplit > 0.001) {
        float off = uChromaticSplit * 0.012;
        float r = texture(DiffuseSampler0, clamp(uv + vec2(off, 0.0), 0.001, 0.999)).r;
        float g = texture(DiffuseSampler0, clamp(uv, 0.001, 0.999)).g;
        float b = texture(DiffuseSampler0, clamp(uv - vec2(off, 0.0), 0.001, 0.999)).b;
        col = vec3(r, g, b);
    } else {
        col = texture(DiffuseSampler0, clamp(uv, 0.001, 0.999)).rgb;
    }

    // 3. Milky Beta Whiteout fog boost using depth buffer (v1.4.0: >= 50% thinner so distant Beta landmarks & entities stay legible)
    if (uWhiteoutFog > 0.001) {
        float depth = texture(DiffuseDepthSampler, clamp(uv, 0.001, 0.999)).r;
        float fogFactor = smoothstep(0.945, 0.9985, depth) * uWhiteoutFog;
        vec3 milk = vec3(0.95, 0.96, 0.95);
        col = mix(col, milk, clamp(fogFactor, 0.0, 0.46));
    }

    // 4. Progressive Stage 0-4 desaturation
    if (uDesaturation > 0.001) {
        float luma = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(col, vec3(luma), clamp(uDesaturation, 0.0, 0.92));
    }

    // 5. Nostalgic warm Beta / golden morning wash
    if (uBetaWarmth > 0.001) {
        vec3 warm = col * vec3(1.06, 1.02, 0.92) + vec3(0.03, 0.02, 0.0);
        col = mix(col, warm, clamp(uBetaWarmth, 0.0, 1.0));
    }

    // 6. Strobe / monochrome flash (converted to smooth dark blackout under Flash Guard)
    if (uStrobeInvert > 0.001) {
        if (uFlashGuard > 0.5) {
            col *= (1.0 - clamp(uStrobeInvert * 0.82, 0.0, 0.88));
        } else {
            float luma = dot(col, vec3(0.299, 0.587, 0.114));
            vec3 highContrast = vec3(step(0.42, luma));
            float flicker = step(0.5, fract(uTime * 16.0));
            vec3 fx = mix(highContrast, 1.0 - highContrast, flicker * 0.65);
            col = mix(col, fx, clamp(uStrobeInvert, 0.0, 1.0));
        }
    }

    // 7. Subtle analog grain during tears/high corruption
    if (uGlitchTear > 0.05 || uDesaturation > 0.35) {
        float grain = (hash12(uv * 512.0 + vec2(uTime * 13.0, uTime * 7.0)) - 0.5) * 0.06 * max(uGlitchTear, uDesaturation * 0.5);
        col += vec3(grain);
    }

    // 8. Oppressive Stage 0-4 vignette (v1.4.0: clamped dark-crush curve so shadows never collapse to pure #000000)
    if (uVignette > 0.001) {
        vec2 centered = texCoord - 0.5;
        float dist = length(centered) * 1.414;
        float vig = smoothstep(0.52, 1.32, dist) * clamp(uVignette, 0.0, 0.62);
        col *= (1.0 - vig);
        if (uStrobeInvert < 0.05) {
            vec3 shadowFloor = vec3(0.024, 0.026, 0.030) * (1.0 - vig * 0.45);
            col = max(col, mix(col, shadowFloor, 0.55));
        }
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
