# Zero-cost private beta hosting decision

Reviewed 29 December 2026. The owner requires **$0 total**, no purchases, no paid trials, no billable resources and no automatic charges. No provider account or deployment was created. A service with a free headline price is not suitable unless the whole Spring Boot, React, PostgreSQL, Keycloak and HTTPS stack can run continuously with persistent storage and a reliable $0 backup path.

| Option | Advertised free capacity | Limitation for CareerRadar | Decision |
|---|---|---|---|
| Existing Mac and recovered local Docker environment | $0 new hosting charge; production-like four-service idle sample approximately 993 MiB RAM, brief load approximately 1,012 MiB | Availability depends on power, network, sleep policy and the external SSD. No off-site backup or invited-user access has been approved. | **Only currently validated $0 full-stack host. Keep access isolated pending security and backup decisions.** |
| Existing owner-controlled Ubuntu LTS machine, if available | $0 new service charge if hardware, power, network and backup capacity already exist | Hardware and network availability have not been established. Follow PRODUCTION_RUNBOOK.md; validate separately. | Conditional alternative, not an assumed resource. |
| Oracle Cloud Always Free | Up to 2 Arm OCPU and 12 GiB RAM equivalent under current Always Free quota; subject to regional capacity | Sign-up requires a payment card and starts a free trial with credits; temporary card authorization can occur. Free resource availability is not guaranteed. The owner's no-trial/no-billable-resource rule excludes account creation. | **Do not sign up or provision.** |
| Google Cloud Free Tier | One eligible e2-micro in specified US regions | Too small for the validated full stack; Free Trial/billing account mechanics and limits do not provide a suitable no-risk continuous host. | Excluded. |
| Render free services | Free web service and one free PostgreSQL database | Web service sleeps after 15 minutes idle; filesystem is ephemeral; free PostgreSQL expires after 30 days. Monthly included usage can suspend service or incur charges if a payment method exists. | Excluded for continuous private beta. |

The previously considered OVHcloud 4 GiB and 8 GiB VPS options and off-site object storage have **nonzero** monthly cost, regardless of tax treatment. They are outside the $0 budget. No paid VPS, domain or backup product is recommended or authorized; exact checkout tax is immaterial to this decision. Existing local hardware has no new hosting invoice, but its electricity, connectivity, disk wear and maintenance are real owner costs and have not been measured. A zero-charge hosted service with all required durability and operational properties was not identified.

The local backup plan needs a separate encrypted copy outside the Docker data store and an actual restoration check. Apple's existing account may include 5 GiB free iCloud capacity, but free space, sync completion and suitability for encrypted dumps have not been verified. Do not send credentials, database dumps or personal data to iCloud without a separate decision and a successful encrypted restore rehearsal. An external SSD containing both the active Docker store and its backups is not an off-site backup.

Private access could remain limited to the owner's existing local network until a no-charge access method and its terms are verified. Tailscale Personal is advertised at $0 for up to six users but is designated for noncommercial use, so do not presume a product private beta qualifies. Do not create an account or expose Keycloak, PostgreSQL or administration endpoints while this is unresolved.

## Official evidence

- [Oracle Free Tier FAQ: trial and payment-card verification](https://www.oracle.com/cloud/free/faq/)
- [Oracle Always Free resource limits and capacity](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)
- [Google Cloud Free Tier VM limits](https://docs.cloud.google.com/free/docs/free-cloud-features)
- [Render free service, database lifetime and usage limits](https://render.com/docs/free)
- [Apple free iCloud storage](https://support.apple.com/en-us/108047)
- [Tailscale Personal plan and noncommercial scope](https://tailscale.com/pricing?plan=personal)
- [Docker Engine on Ubuntu and firewall warning](https://docs.docker.com/engine/install/ubuntu/)
