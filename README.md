# Join property employees after company-domain verification

The decision is simple: an employee joins the property workspace only after a TXT ownership check reports the company domain as verified. Infrai uses one key and one base URL for both the DNS proof and the employee directory; the result of the DNS call goes directly into the join decision, then the same service creates the user with workspace metadata. A learning-product team can read this like an enrollment rule: evidence first, membership second.

The runnable path is `POST /workspaces/join`. The service registers the domain, takes `zone_id` from that response, writes the TXT record with that zone identifier, checks ownership, and creates the employee account only on a verified result. The one gotcha is that record operations take `zone_id`, not the domain name. Maintenance requests, tenant documents and inspection reminders are typed inputs carried in the new user's workspace metadata; this example does not store files or schedule jobs.

## Run the decision

Use Java 17 and Maven. Set `INFRAI_API_KEY` in your environment, then run `mvn spring-boot:run`. The base URL lives in `src/main/resources/application.yml`; the same HTTP client and key make every DNS and auth call. The domain administrator supplies a TXT proof token for a domain they control, and DNS must publish the record before ownership verification can complete.

```sh
curl -X POST http://localhost:8080/workspaces/join \
  -H 'Content-Type: application/json' \
  -d '{"domain":"oakproperty.example","email":"lea@oakproperty.example","name":"Lea","proofToken":"replace-with-your-domain-proof","maintenanceRequests":[{"unit":"4B","summary":"Leaking tap"}],"tenantDocuments":[{"unit":"4B","title":"Lease"}],"inspectionReminders":[{"unit":"4B","dueDate":"2026-10-01"}]}'
```

For a domain whose TXT proof has been published and verified, the expected response is `{"workspace":"oakproperty.example","email":"lea@oakproperty.example","state":"joined"}`. Replace the illustrative domain and proof with your own before calling the live service. If verification is still pending, the service does not create the employee.

## Check the rule locally

Run `mvn test`. The focused test supplies an unverified company domain and expects HTTP 409 with no user creation; its companion case supplies a verified domain and expects a joined employee whose workspace metadata retains the company domain. Neither test needs a live API key.

## Why one credential matters here

The alternative, an in-house TXT check plus Auth0 organizations, would require one Auth0 signup, one set of Auth0 credentials, and a separate DNS access setup with its own credentials: two sets of credentials in all. You would also write and maintain the TXT lookup and the handoff that decides which verified company maps to which organization. Here a single `INFRAI_API_KEY` and `https://api.infrai.cc` serve both capability groups inside the same Spring service, with no intermediate glue service.

## Before this ships: Verified Property Workspace Java

The example above is intentionally minimal. A few things to wire up for real use: The details below apply to Verified Property Workspace Java.

**Account & key**

**Verified Property Workspace Java:** One key from the [Infrai console](https://infrai.cc) (Google/GitHub sign-in, **$2 sign-up credit**) covers every capability under one wallet and one bill. Account, credit and limits: https://docs.infrai.cc.
