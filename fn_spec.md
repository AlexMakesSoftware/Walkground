# Functional Specification
## Procedural Live Wallpaper for Android

**Status:** Revised 26 December 2026, following the design proposal  
**Platform:** Android  
**Distribution target:** F-Droid  
**Minimum Android version:** Proposed Android 8.0 (API 26), subject to technical validation

---

## 1. Purpose

The application shall provide a collection of attractive, animated, procedurally generated environments that can be used as Android live wallpapers.

Environments shall create the impression of an animated world rather than a conventional static background. Depending on the environment, the viewpoint may move horizontally, travel through a landscape, or move above a landscape.

The application shall prioritise visual quality, smooth and restrained movement, low resource consumption, and minimal impact on battery life.

## 2. Scope

### 2.1 Included functionality

The initial release shall provide:

- One environment type, walk-through. Side-scrolling and fly-over follow once it has been proven on a physical device.
- Procedural generation of individual environments.
- A selection and preview experience.
- Application of an environment as an Android live wallpaper.
- A limited set of user customisation options.
- Lock-screen display where Android's own wallpaper screen offers it.
- Operation without an internet connection.

### 2.2 Excluded functionality

The initial release shall not include:

- Interactive scenes or touch-responsive objects.
- Weather simulation.
- Night-time, dawn or dusk environments.
- Network-dependent content or services.
- User-created environment definitions.
- Persistent world progression or saved world states.
- Social features, accounts or content sharing.

These exclusions do not prevent their consideration in future releases.

## 3. Environment Types

The application is intended to offer a collection of predefined environment types. The initial release shall include the walk-through type only.

The planned categories are:

**Side-scrolling environments**

The viewpoint moves horizontally through a procedurally generated landscape.

**Walk-through environments**

The viewpoint travels through a landscape, giving the impression of moving through the environment.

**Fly-over environments**

The viewpoint travels above a landscape, giving the impression of flying over or surveying the world below.

The categories describe the visual experience and expected behaviour, not the implementation.

Additional environment types may be introduced in future releases.

## 4. Procedural Generation

Each environment shall be procedurally generated rather than consisting solely of a fixed, pre-rendered animation.

- Each newly generated world shall use a random seed.
- Different generations of the same environment type should produce recognisably different results.
- Generated worlds shall contain sufficient variation to avoid obvious repetition during normal viewing.
- Generation shall produce coherent environments rather than arbitrary arrangements of unrelated visual elements.
- The generated environment shall be suitable for continuous animation.
- Generation shall not require network access.

Worlds are ephemeral. The application is not required to preserve a particular generated world across application restarts, wallpaper replacement or device reboots.

The application shall not require users to manage seeds or world-generation parameters.

## 5. Environment Appearance and Animation

Environments shall be visually attractive and provide a sense of depth, scale and movement.

Depending on the environment, suitable animated elements may include:

- Vegetation and foliage.
- Water and other natural features.
- Clouds.
- Wildlife.
- Other environmental details appropriate to the setting.

These are examples of possible content, not mandatory elements in every environment.

Animation shall be continuous while the wallpaper is visible, without requiring user interaction.

### 5.1 Movement

Movement shall be restrained rather than fast or distracting.

The default movement speed shall be slow to moderate.

The animation shall avoid abrupt changes in speed, unnecessary movement, distracting repetition and visible discontinuities.

### 5.2 Lighting

The initial release shall use daytime lighting.

Alternative times of day, including dawn, dusk and night, are outside the initial scope.

### 5.3 Visual consistency

Generated environments shall maintain visual coherence throughout their animation.

The application shall avoid visible rendering defects, including:

- Flickering.
- Unintended gaps or exposed areas.
- Abrupt transitions.
- Incorrectly overlapping objects.
- Unintended changes in object scale or position.
- Noticeable repetition caused by inadequate procedural variation.

## 6. User Interface and Configuration

The application shall provide a straightforward interface for selecting and configuring environments.

Users shall be able to:

- Browse available environment types, once there is more than one.
- Preview an environment before applying it.
- Apply an environment using the standard Android live-wallpaper selection experience.
- Configure the available customisation options.
- Choose between the home screen, lock screen, or both through Android's own wallpaper screen, where it offers these choices.

The preview shall provide a reasonable representation of the wallpaper as it will appear when applied.

### 6.1 Customisation

The application shall provide a modest selection of meaningful customisation options.

At a minimum, users shall be able to adjust animation speed within the intended slow-to-moderate range.

Additional options may include visual density, environmental detail or other settings that materially improve the experience.

Customisation shall not require users to understand procedural-generation parameters or technical rendering concepts.

The application shall provide sensible defaults so that an environment can be selected and applied without configuration.

## 7. Android Platform Requirements

The application shall behave as a standard Android live wallpaper and integrate with the platform's wallpaper selection and configuration experience.

### 7.1 Compatibility

The application should support as many Android versions as reasonably practical.

The proposed minimum supported version is Android 8.0 (API 26). The technical design shall validate this choice against the intended graphics capabilities and the practical cost of supporting older devices.

The application shall accommodate differences in:

- Screen dimensions and aspect ratios.
- Screen resolutions and pixel densities.
- Display refresh rates.
- Device performance and available graphics capabilities.
- Android version and manufacturer-specific behaviour.

The application shall not assume that every supported device provides identical graphics hardware or capabilities.

Where a device lacks an optional capability, the application shall either provide an appropriate alternative or clearly indicate that the relevant environment is unavailable.

### 7.2 Wallpaper visibility and lifecycle

The application shall respect Android's live-wallpaper lifecycle and visibility state.

- Rendering shall take place only while the wallpaper is actually visible.
- When the wallpaper becomes invisible, animation and unnecessary processing shall stop.
- When the wallpaper becomes visible again, animation shall resume without requiring the user to reapply it.
- When the display is switched off, the application shall not continue unnecessary rendering, animation or world-generation work.
- The application shall handle wallpaper preview, application, replacement and removal without instability.
- Resources shall be released when no longer required.
- The application shall recover correctly from normal Android lifecycle events, including process termination and recreation.

The application shall not use wake locks or otherwise attempt to prevent the device from sleeping.

It shall not run an independent persistent background process to maintain wallpaper animation.

### 7.3 Lock-screen behaviour

The application shall have no lock-screen setting of its own. Android's wallpaper screen decides whether the wallpaper appears on the lock screen.

Where no separate lock-screen wallpaper is set, Android may show the live wallpaper there too. The application cannot prevent this.

The display being switched off shall always take precedence: no unnecessary rendering or animation work shall continue while the screen is off.

The application shall account for differences in lock-screen wallpaper support between Android versions and device manufacturers.

## 8. Performance and Resource Requirements

The application shall be designed to minimise battery consumption and resource usage.

- Animation shall not consume CPU or GPU resources while the wallpaper is invisible.
- Procedural generation shall not continue unnecessarily after the generated environment is ready.
- Resource consumption shall remain bounded during extended operation.
- Memory usage shall not grow continuously during normal wallpaper operation.
- Rendering shall adapt to the capabilities of the device.
- Animation shall remain visually smooth on supported devices without imposing excessive resource demands.
- The application shall avoid unnecessary work when the visible result has not changed.
- The application shall not interfere unnecessarily with foreground applications or normal device operation.

Battery consumption and performance shall be assessed through testing on physical devices, including extended periods of normal wallpaper use.

## 9. Privacy and Offline Operation

The application shall operate entirely offline.

- An internet connection shall not be required to install, configure, generate or display wallpapers.
- No account or registration shall be required.
- No personal information shall be collected or transmitted.
- No advertising, tracking or analytics services shall be included.
- No remote content or external service shall be required for core functionality.

The application shall not request permissions that are unnecessary for its stated functionality.

## 10. Open Source and Distribution

The application shall be suitable for distribution through F-Droid.

- The complete application source code shall be publicly available.
- The application shall use a F-Droid-compatible free and open-source licence.
- All dependencies required to build and run the application shall be compatible with FOSS distribution.
- The application shall not depend on proprietary Google services or other proprietary infrastructure.
- The application shall be independently buildable from its published source.
- Core functionality shall not depend on subscriptions, paid services or externally hosted infrastructure.

## 11. Reliability

The application shall:

- Remain stable during extended wallpaper operation.
- Handle repeated previewing and environment selection without accumulating unnecessary resources.
- Recover from normal Android lifecycle transitions.
- Handle changes in screen dimensions and orientation appropriately.
- Avoid crashes or unrecoverable states when graphics resources are unavailable or recreated.
- Continue to operate correctly after the device is restarted, without requiring manual intervention beyond normal Android wallpaper restoration.

## 12. Acceptance Criteria

The initial release shall be considered functionally complete when the following can be demonstrated:

1. A user can select the walk-through environment.
2. Each environment type produces procedurally generated worlds with visible variation between generations.
3. The user can preview an environment before applying it.
4. The user can apply an environment as a live wallpaper through Android's standard wallpaper experience.
5. The supported environment types exhibit their intended movement and viewpoint.
6. Animation speed can be customised within the specified range.
7. Environments display coherent daytime scenes.
8. The wallpaper operates without an internet connection.
9. The application follows the lock-screen choice made on Android's own wallpaper screen.
10. Animation and unnecessary processing stop when the wallpaper is not visible.
11. No unnecessary rendering or animation work continues while the display is switched off.
12. The application does not prevent the device from sleeping.
13. Memory and resource consumption remain bounded during extended operation.
14. The application handles normal Android lifecycle events without crashing or requiring the user to reapply the wallpaper.
15. The application operates correctly on the minimum supported Android version and on the current Android version used for testing.
16. The application can be built from its published source and is suitable for F-Droid distribution.

---

## 13. Matters for Technical Design

The following are deliberately not prescribed by this specification. The technical design shall evaluate and document appropriate choices:

- Programming language and application structure.
- Rendering technology and graphics API.
- 2D, 2.5D or 3D representation of environments.
- Procedural-generation techniques and variation strategies.
- Animation scheduling and frame-rate management.
- Resource management and graphics-device compatibility.
- Configuration storage and lifecycle handling.
- Automated testing and performance measurement.

Any proposed implementation must satisfy the functional, compatibility, performance, privacy and distribution requirements above.
