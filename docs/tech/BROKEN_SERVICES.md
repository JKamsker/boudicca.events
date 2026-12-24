# Broken EventCollectors and Enrichers

Websites change all the time, so sooner or later every EventCollector will stop working. If you cannot fix it immediately please mark it as broken
instead of deleting it or commenting it out.

## Marking something as broken

Add the [@Broken](../../boudicca.base/common-model/src/main/kotlin/base/boudicca/Broken.kt) annotation to the class of the EventCollector or Enricher:

```kotlin
@Broken(
    reason = "the website has a new design, the selector for the event list does not find anything",
    since = "2026-12-24",
    issue = "https://github.com/boudicca-events/boudicca.events/issues/123",
)
class FooCollector : TwoStepEventCollector<String>("foo") {
```

* Only `reason` is required. The more precise it is, the easier it is to fix.
* Please only use named arguments and plain strings, because the workflow reads them directly from the sourcecode.
* Broken services are ignored in production, there will only be a warning in the log.

## Checking a collector

This collects from the real website without ingesting anything. It prints some of the events, and fails if there are none or if there were too many
errors (more than 5% of the events). It
also works for broken collectors. You can use the name or the class name, and also multiple of them:

```shell
./gradlew :boudicca.events:eventcollectors:checkCollectors --args="posthof FooCollector"
```

## Automatic fixes

The workflow [autofix-broken.yml](../../.github/workflows/autofix-broken.yml) runs every Monday, and can also be started manually for all or only one class.
For each broken service it

1. lets Claude Code find and fix the problem,
2. verifies the fix in a clean environment: only sourcecode of this module is changed, `@Broken` is removed, build and tests are successful, and a
   collector collects events from the real website,
3. creates a pull request from the branch `autofix/<ClassName>`. Nothing is merged automatically, a human always has to review it.

If it could not be fixed the job fails, and the log contains the explanation. There will be a new try next week. If the branch with its pull request still exists the service will be skipped, so
delete the branch if you close a pull request and want to have a new try.

### Setup

| What                                                                                   | Where                             | Required | Description                                                                                                                                                         |
|----------------------------------------------------------------------------------------|-----------------------------------|----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `ANTHROPIC_API_KEY`                                                                    | Actions secret                    | yes      | Without it the workflow does nothing. Please use a separate key with a spending limit                                                                               |
| `Allow GitHub Actions to create and approve pull requests`                             | Settings -> Actions -> General    | yes      | Not needed if there is an `AUTOFIX_PR_TOKEN`                                                                                                                         |
| `AUTOFIX_PR_TOKEN`                                                                     | Actions secret                    | no       | Fine-grained token with write access to contents and pull requests. Without it the normal CI does not start for the pull requests until somebody closes and reopens them |
| `AUTOFIX_MODEL`                                                                        | Actions variable                  | no       | Model to use, otherwise the default of Claude Code                                                                                                                  |
| `AUTOFIX_MAX_TURNS`                                                                    | Actions variable                  | no       | Limit for the work (and costs) per service, default is 100                                                                                                          |

### Security

The AI reads websites, and they could contain text which tries to manipulate it. Because of that the work is split up into separate jobs: the job with the AI
cannot write to the repository, the job which executes the changed code has no secrets, and the job which creates the pull request does not execute any
changed code. The API key is hidden from commands started by the AI, but this is only best-effort, so please set a spending limit.
