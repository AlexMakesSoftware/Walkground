# Walkground

An Android live wallpaper: a slow walk through made-up low-poly landscapes, different each time. It works offline and needs Android 8.0 or later. It hasn't been released yet.

![Eight generated scenes](design/walkthrough-stills.png)

*Scenes from the browser prototype, which the wallpaper matches closely.*

## Battery use

**Walkground only draws while you can see it.** It stops completely, and uses no battery for drawing, whenever:

- an app covers the home screen
- the screen is off, including when the phone is asleep

It carries on from the same place when you come back.

The walk pauses while Battery Saver is on, or if the phone becomes very hot. It shows a still picture, and starts again from the same place afterwards. Android 8 and 9 don't report heat, so only Battery Saver applies there.

While it's showing, it uses about **1.2% of the battery an hour** more than a still picture. If your home screen is showing for 30 minutes a day in total, that's about 0.6% of the battery a day.

If you also choose it for your lock screen, it draws there too while the screen is on.

This was measured on a Samsung Galaxy A33 (5,000 mAh battery, Android 16), in one of the heaviest scenes. Other phones will differ. The method and full figures are in [ticket 5](https://github.com/AlexMakesSoftware/Walkground/issues/5).

## More

- [What it should do](fn_spec.md)
- [Design](design/proposal.md) and [decisions](docs/adr/)
