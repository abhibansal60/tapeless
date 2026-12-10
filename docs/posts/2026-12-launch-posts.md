# Launch posts (drafts, not posted)

Drafts for LinkedIn, r/androidapps, XDA and X. Written in the same voice and rules as the Free Island launch posts (`free-island-dev`, `docs/posts/2026-11-17-launch-posts.md`). Nothing here has been posted.

## Gate: post only when all of these are true

- [ ] **OBA disclosure.** Tapeless is declared on the OBA filing the same way Free Island is (published under The Town Labs, free, no income). Check every post below against that wording before it goes out.
- [ ] **Play approval.** The app is live on Google Play. https://play.google.com/store/apps/details?id=dev.abhibansal.tapeless returned 404 on 2026-12-10 because the app is still in review; it works only after approval.
- [ ] **Pixel tape test.** Measured 30 cm, 1 m and 2.5 m against a real tape on the Pixel, with under 2% error at 1 m. The accuracy line in the posts depends on it.
- [ ] You have two free hours after each post to answer comments.

## Rules for every post

- Personal voice: "I built". Never: product, startup, customers, support me, sponsor, Pro, "more apps coming", hire me.
- No money links (no Buy Me a Coffee). No request for ratings or upvotes.
- Say "no internet permission of its own". Never say "no tracking", "offline only" or "nothing leaves your phone": ARCore (Google Play Services for AR) sends Google some usage data.
- Accuracy is an estimate: "about 1 to 2 cm at 1 m". No other accuracy claim.
- No claims about other measuring apps.

## Schedule (IST)

| Day | Time | Channel |
|---|---|---|
| D1 (Tue to Thu) | 18:30 | LinkedIn, and X the same evening |
| D2 | 19:30 | r/androidapps |
| D3 | 19:30 | XDA |

Avoid 24 to 26 December and 31 December to 1 January. Stop the sequence if the first day shows a serious bug.

## LinkedIn

> When I moved from an iPhone to a Pixel, one small thing I missed was a measuring app that came with the phone.
>
> So I built one, with Claude Code as my pair programmer. It's called Tapeless, and it's now on Google Play.
>
> You point the camera, tap + at one end, move to the other end and tap + again. The length shows on the screen.
>
> It's free, with no ads and no account.
> It has no internet permission of its own.
> It chains points, so you can measure each side of a shelf or a room and see the total.
> It also has a bubble level, and works in cm or inches.
>
> It's an estimate, not a real tape. Expect about 1 to 2 cm of error at 1 m. For cutting wood, check with a tape.
>
> The app comes in 13 languages, including Hindi. If you try it, I'd love to hear how close it gets on your phone. The link is in the first comment.

First comment:

> Tapeless on Google Play: https://play.google.com/store/apps/details?id=dev.abhibansal.tapeless&referrer=utm_source%3Dlinkedin%26utm_campaign%3Dlaunch
>
> It's listed under The Town Labs; I'm Abhinav, the person behind it.
>
> Measuring runs on Google Play Services for AR, which sends Google some usage data. Privacy policy: https://abhibansal.dev/tapeless/privacy
>
> The code is on GitHub under the MIT licence: https://github.com/abhibansal60/tapeless

Attach a short screen recording of a real measurement (an A4 sheet or a door) with nothing personal in the frame.

## Reddit (r/androidapps, flair: Dev)

Read the sidebar and pinned posts on the day. Use the Dev flair and say plainly that you made the app. Post once, in one subreddit, and answer comments; do not cross-post the same text to r/Android or r/GooglePixel. If the sidebar sends app launches to r/droidappshowcase, post there instead.

Title:

> I made a free AR tape measure for Android: no ads, no account, no internet permission of its own

Body:

> I moved from an iPhone to a Pixel this year and wanted a measuring app with no ads, so I made Tapeless.
>
> - Free: no ads, no in-app purchases, no account.
> - No internet permission of its own. You can check it on the Play listing under "App permissions". Measuring runs on Google Play Services for AR (ARCore), which sends Google some usage data, so I won't call it "no tracking".
> - Aims with ARCore's depth data first and falls back to detected surfaces. The reticle turns grey when it has nothing to measure against.
> - Points chain into lines, each with its own length, plus a total. Snaps to points you already placed, so you can close a loop. Undo and clear.
> - Bubble level when the phone lies flat, horizon line when it stands on its edge. The level uses the gravity sensor only, not the camera.
> - cm or inches, picked from your country, with a toggle.
> - One tap saves a screenshot with the measurements and opens the share sheet.
> - 13 languages.
>
> It's an estimate. Expect about 1 to 2 cm of error at 1 m, and more at longer distances or in dim light.
>
> Needs Android 8.0 or newer on a phone that supports ARCore. I built and tested it on a Pixel. If you measure something you know the size of (an A4 sheet is 29.7 cm), I'd like to hear your phone model and what it showed.
>
> I wrote it with a lot of help from Claude Code. The code is MIT: https://github.com/abhibansal60/tapeless
>
> https://play.google.com/store/apps/details?id=dev.abhibansal.tapeless
>
> It's listed under The Town Labs; that's me. Happy to answer anything about how it works.

## XDA

Post in the Android Apps and Games forum.

Title:

> [APP][8.0+][ARCore] Tapeless: free AR tape measure and level, no INTERNET permission, MIT

Body:

> Tapeless measures real objects with the camera through ARCore. Tap + at one end, move to the other, tap + again.
>
> - Free, no ads, no in-app purchases, no account
> - No INTERNET permission of its own (ARCore itself sends Google usage data; see the privacy policy)
> - Aims with the ARCore Depth API first, detected planes as fallback
> - Chains points into lines with each length and a total, snaps to placed points, undo and clear
> - Bubble level and horizon line from the gravity sensor
> - cm or inches, 13 languages
> - Screenshot and share in one tap
>
> Accuracy is an estimate: about 1 to 2 cm at 1 m, worse at longer distances and in dim light.
>
> Requirements: Android 8.0+, a phone on Google's ARCore supported devices list.
>
> Tested on Pixel only. **Please post your phone model, Android version and what it read for something of known size** (an A4 sheet is 29.7 cm).
>
> Download: https://play.google.com/store/apps/details?id=dev.abhibansal.tapeless&referrer=utm_source%3Dxda%26utm_campaign%3Dlaunch
> Source (MIT): https://github.com/abhibansal60/tapeless
> Privacy policy: https://abhibansal.dev/tapeless/privacy

## X

> I built a free AR tape measure for Android. No ads, no account, no internet permission of its own.
>
> Tap + at each end, chain points around a room, or use the bubble level. About 1 to 2 cm off at 1 m.
>
> https://play.google.com/store/apps/details?id=dev.abhibansal.tapeless

## The first two hours

- Reply to every comment within about 15 minutes.
- For a bad reading, ask for phone model, Android version, the light, the distance and the true length.
- If someone asks about data: the app has no internet permission; ARCore is Google's and sends Google usage data; link the privacy policy.
- Do not argue about other apps. Do not edit links into a post later.
- If a post is removed, read the reason and appeal once.
