# Product Context

## 1. Application Overview

The application is a digital wellbeing and behavioral awareness platform designed to help users identify, understand, and reduce compulsive digital behaviors.

Rather than relying primarily on application blocking and screen-time restrictions, the application focuses on behavioral pattern detection, personalized interventions, self-reflection, habit substitution, and positive reinforcement.

The primary objective is to help users develop intentional digital habits and reclaim time for meaningful activities.

### Core Product Principles

- Encourage intentional technology usage.
- Detect compulsive behavior rather than treating all screen time as harmful.
- Understand the motivation behind application usage.
- Avoid unnecessary interventions during legitimate usage.
- Encourage healthier alternatives to compulsive behaviors.
- Provide personalized, friendly, and non-judgmental feedback.
- Support recovery without shame or punishment.
- Respect user privacy.

## 2. Behavioral Detection

### 2.1. Compulsive Usage Patterns

Detect potentially compulsive behaviors, including:

- **Check-and-close:** Repeatedly opening and closing an application within short periods.
- **Late-night usage:** Opening applications during late-night hours.
- **App switching:** Frequent switching between applications.
- **Habit substitution:** Detecting when a user replaces one compulsively used application with another, such as replacing Instagram with X.

### 2.2. Application Risk Classification

Classify applications according to their potential for compulsive usage.

Examples:

- High-risk applications: TikTok, Instagram Reels, and similar short-form content platforms.
- Lower-risk applications: Email clients and other utility applications.
- Special-risk categories: Stock trading, cryptocurrency, and gambling applications.

Application classification should inform behavioral detection without automatically treating every interaction with a high-risk application as problematic.

### 2.3. Workaholism Detection

- Detect usage of work-related applications outside working hours.
- Monitor applications such as Microsoft Teams, Slack, and Linear.
- Allow users to configure their own working hours.
- Distinguish legitimate work activity from potentially unhealthy after-hours usage.

### 2.4. User-Defined Compulsive Applications

- Allow users to manually mark an application as compulsive.
- Incorporate user-defined classifications into behavioral detection.

### 2.5. False Positive Prevention

- Avoid flagging normal and intentional application usage.
- Consider usage patterns and context rather than application identity alone.
- Minimize unnecessary interventions.

## 3. Personalized Nudges

### 3.1. Behavioral Notifications

- Deliver notifications when potentially compulsive behavior is detected.
- Use friendly, casual, and personalized language.
- Encourage awareness instead of immediately restricting access.

### 3.2. Intent-Based Interventions

- Ask users why they opened an application.
- Encourage users to reflect on their intentions.
- Collect responses to better understand the motivations behind compulsive usage.

### 3.3. Contextual Check-Ins

Allow users to optionally provide information about their current context, such as:

- Alone.
- With friends.
- Working.
- Practicing a hobby.

### 3.4. Wellbeing Check-Ins

- Occasionally ask users how they are feeling.
- Allow users to reflect on their current emotional state.

### 3.5. Adaptive Personalization

- Learn from previous user responses.
- Adapt future nudges based on historical interactions.
- Personalize interventions according to individual behavioral patterns.

## 4. Habit Substitution

### 4.1. Alternative Activity Suggestions

Suggest healthier activities as alternatives to compulsive digital usage.

Examples:

- Reading.
- Listening to music.
- Going for a walk.
- Practicing a hobby.

### 4.2. Hobby Logging

- Allow users to manually record alternative activities.
- Track activities performed instead of compulsive application usage.
- Support personal hobbies, such as playing guitar.

### 4.3. Adaptive Activity Recommendations

- Learn which alternative activities work best for each user.
- Personalize future activity recommendations based on previous experiences.

## 5. Dashboard and Analytics

Provide an at-a-glance overview of behavioral progress and digital wellbeing.

### 5.1. Usage Comparison

- Display application usage trends.
- Compare current usage against historical periods.
- Highlight reductions in application usage.

Example: "YouTube usage is down 2 hours compared to the last two weeks."

### 5.2. Reclaimed Time

- Calculate time reclaimed through reduced application usage.
- Display reclaimed time over weekly periods.

Example: "You got back 4 hours this week."

### 5.3. Personal Goals

- Allow users to associate reclaimed time with meaningful personal goals.
- Encourage users to spend reclaimed time on their chosen goals.

Example: "Use your reclaimed time for learning guitar."

## 6. Reflection

### 6.1. Response History

- Store previous responses to behavioral nudges and check-ins.
- Allow users to review their historical responses.

### 6.2. Private Notes

- Allow users to write private notes to themselves.
- Keep personal reflections private.

### 6.3. Daily Journaling

- Allow users to maintain a daily journal.
- Encourage reflection on behaviors, emotions, and progress.

### 6.4. Recovery Mode

- Support users experiencing setbacks or returning to compulsive habits.
- Encourage recovery without shame, punishment, or negative reinforcement.

## 7. Therapist Reporting

### 7.1. Session-Based Reports

- Generate behavioral summaries covering the period since the user's last therapy session.
- Provide information that users can voluntarily share with their therapist.

### 7.2. Custom Reporting Periods

- Generate reports for a custom date range.
- Support reports covering the user's entire available history.

### 7.3. Private Data Export

- Allow users to privately export their historical information.
- Support continuity when switching therapists.
- Keep the user in control of sharing their information.

## 8. Engagement

### 8.1. Gamification — Mandatory Feature

Introduce gamification mechanisms to encourage continued engagement, healthier digital habits, and positive behavioral change.

Gamification uses badges and personal records. It does not use points or XP.

### 8.2. Social Features

Introduce social functionality to support user engagement.

The specific social interactions and sharing mechanisms are not yet defined.

## 9. Business Model

### 9.1. Premium AI Coach

- Offer an opt-in AI coach as the paid tier.
- It runs on our own server with an in-house open model; no third-party AI.
- It receives only minimal summaries. Requests are processed, never stored and never used for training.

It is not built yet. See [master-prompt.md](master-prompt.md) section 5.

## 10. Future and Optional Features

The following features are potential extensions and are not mandatory for the initial implementation.

### 10.1. Content and Application Blocking

- Short-form content blocking.
- Application-level blocking.

### 10.2. Productivity Tools

- Pomodoro timer.
- Focus mode.

### 10.3. Device Synchronization and Usage Limits

- Synchronization between devices.
- Watch-time limits.

### 10.4. YouTube Customization

- YouTube thumbnail overlays.

### 10.5. General Wellbeing Tracking

- Habit tracking.
- Sleep tracking.
- Water consumption tracking.
- Meal tracking.

### 10.6. Additional Features

- Task Stack.
- Sleepy State.

The behavior and requirements of Task Stack and Sleepy State are not yet defined.

## 11. Product Scope and Implementation Guidance

- Behavioral detection, nudges, habit substitution, analytics, reflection, therapist reporting, and engagement constitute the main product vision.
- Gamification is explicitly identified as a mandatory feature.
- Features categorized as future or optional should not be treated as mandatory implementation requirements.
- The application should prioritize behavioral awareness over restrictive mechanisms.
- Behavioral detection should identify potentially compulsive patterns rather than make medical diagnoses.
- Personalization should evolve based on user interactions.
- Privacy and user control should remain central to the application.
- Undefined product requirements should not be silently replaced with assumed functionality.
- Technical architecture, technology stack, data models, implementation priorities, and platform-specific constraints are defined separately.
