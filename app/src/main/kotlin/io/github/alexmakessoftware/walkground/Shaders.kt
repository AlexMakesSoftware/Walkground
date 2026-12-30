package io.github.alexmakessoftware.walkground

/** The sky's colour in any direction, and fading into it. Shared by every fragment shader. */
private const val FRAGMENT_START = """#version 300 es
precision highp float;
const float HORIZON_UP_TO = 0.06;
const float ZENITH_FROM = 0.75;
uniform vec3 zenith;
uniform vec3 horizon;
uniform float openingHaze;
out vec4 result;

vec3 sky(vec3 direction) {
    return mix(horizon, zenith, smoothstep(HORIZON_UP_TO, ZENITH_FROM, direction.y));
}

vec4 inHaze(vec3 seen, vec3 direction, float haze) {
    return vec4(mix(seen, sky(direction), 1.0 - (1.0 - haze) * (1.0 - openingHaze)), 1.0);
}
"""

/** For strips, animals and background birds. The extra number is how much a corner sways in the wind. */
internal const val STRIP_VERTEX_SHADER = """#version 300 es
layout(location = 0) in vec3 position;
layout(location = 1) in vec3 colour;
layout(location = 2) in float sway;
const float SWAY_ACROSS = 0.09;
const float SWAY_ALONG = 0.05;
// Plants a little way apart sway out of step, by this many radians for each metre.
const vec2 OUT_OF_STEP_ACROSS = vec2(0.35, 0.2);
const float OUT_OF_STEP_ALONG = 0.5;
uniform mat4 view;
uniform vec3 offset;
uniform float swayAngle;
out vec3 cornerColour;
out vec3 fromCamera;

void main() {
    fromCamera = position + offset;
    fromCamera.x += sway * SWAY_ACROSS * sin(swayAngle + dot(position.xz, OUT_OF_STEP_ACROSS));
    fromCamera.z += sway * SWAY_ALONG * sin(swayAngle * 2.0 + position.x * OUT_OF_STEP_ALONG);
    cornerColour = colour;
    gl_Position = view * vec4(fromCamera, 1.0);
}
"""

internal const val STRIP_FRAGMENT_SHADER = FRAGMENT_START + """
const float HAZE_START_METRES = 14.0;
const float HAZE_FULL_METRES = 155.0;
in vec3 cornerColour;
in vec3 fromCamera;

void main() {
    float metres = length(fromCamera);
    float clearness = 1.0 - clamp((metres - HAZE_START_METRES) / (HAZE_FULL_METRES - HAZE_START_METRES), 0.0, 1.0);
    result = inHaze(cornerColour, fromCamera / metres, 1.0 - clearness * clearness);
}
"""

/** For mountains, foothills and clouds. The extra number is how snowy a face is; clouds don't use it. */
internal const val FAR_VERTEX_SHADER = """#version 300 es
layout(location = 0) in vec3 position;
layout(location = 1) in vec3 colour;
layout(location = 2) in float snowiness;
uniform mat4 view;
uniform vec3 offset;
out vec3 cornerColour;
out vec3 fromCamera;
out float cornerSnowiness;

void main() {
    fromCamera = position + offset;
    cornerColour = colour;
    cornerSnowiness = snowiness;
    gl_Position = view * vec4(fromCamera, 1.0);
}
"""

internal const val FAR_HILL_FRAGMENT_SHADER = FRAGMENT_START + """
const vec3 SNOW = vec3(1.0, 1.02, 1.05);
const float SNOW_EDGE = 0.03;
const float HAZE_LOST_WITH_HEIGHT = 0.66;
const float HAZE_THINS_FROM = 0.05;
const float HAZE_THINNEST_FROM = 0.16;
uniform vec3 rock;
uniform float snowline;
in vec3 cornerColour;
in vec3 fromCamera;
in float cornerSnowiness;

void main() {
    vec3 direction = normalize(fromCamera);
    float haze = 1.0 - HAZE_LOST_WITH_HEIGHT * smoothstep(HAZE_THINS_FROM, HAZE_THINNEST_FROM, direction.y);
    vec3 surface = mix(rock, SNOW, smoothstep(-SNOW_EDGE, SNOW_EDGE, cornerSnowiness - snowline));
    result = inHaze(surface * cornerColour, direction, haze);
}
"""

internal const val CLOUD_FRAGMENT_SHADER = FRAGMENT_START + """
const vec3 GLOW = vec3(1.0, 0.995, 0.98);
const float GLOW_SHARE = 0.62;
const float LEAST_HAZE = 0.22;
const float HAZE_LOST_WITH_HEIGHT = 0.6;
const float HAZE_THINS_FROM = 0.1;
const float HAZE_THINNEST_FROM = 0.4;
in vec3 cornerColour;
in vec3 fromCamera;

void main() {
    vec3 direction = normalize(fromCamera);
    float haze = LEAST_HAZE +
        HAZE_LOST_WITH_HEIGHT * (1.0 - smoothstep(HAZE_THINS_FROM, HAZE_THINNEST_FROM, direction.y));
    result = inHaze(mix(cornerColour, GLOW, GLOW_SHARE), direction, haze);
}
"""

/** One triangle, large enough to cover the whole screen, as far away as anything can be. */
internal const val SKY_VERTEX_COUNT = 3

internal const val SKY_VERTEX_SHADER = """#version 300 es
uniform vec3 forward;
uniform vec3 right;
uniform vec3 up;
uniform vec2 fieldOfView;
out vec3 fromCamera;

void main() {
    vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0;
    fromCamera = right * corner.x * fieldOfView.x + up * corner.y * fieldOfView.y + forward;
    gl_Position = vec4(corner, 1.0, 1.0);
}
"""

internal const val SKY_FRAGMENT_SHADER = FRAGMENT_START + """
in vec3 fromCamera;

void main() {
    result = vec4(sky(normalize(fromCamera)), 1.0);
}
"""
