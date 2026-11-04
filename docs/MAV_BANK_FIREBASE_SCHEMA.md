# MAV Bank rebuild schema

This schema is for the new `:data` layer. The legacy `:app` Firebase implementation and its old seed remain migration references. Do not run the old seed against this schema.

All money is stored as integer VND minor units (`*Minor`), never floating point. Every customer-owned top-level document has `ownerUid`. The Firestore document ID is the stable domain ID. Times are Firestore timestamps.

| Collection | Fields | Client access |
|---|---|---|
| `users/{uid}` | `role` (`CUSTOMER`/`OFFICER`), `fullName`, `phone`, `email`, `address` | Owner read/contact edit; officer read and create customer |
| `identityProfiles/{uid}` | `ownerUid`, `status` (`NOT_VERIFIED/PENDING/VERIFIED/REJECTED`), `cccdNumber`, `verifiedAt`, `updatedAt` | Owner/officer read; officer status update. No CCCD image in this document |
| `biometricStatuses/{uid}` | `ownerUid`, `status` (`NOT_ENROLLED/PENDING/ENROLLED/RE_ENROLL_REQUIRED`), `requestedAt`, `enrolledAt` | Owner/officer read summary only. Officer can request or require re-enrollment; trusted server records successful enrollment |
| `enrollmentRequests/{id}` | `ownerUid`, `officerUid`, `status` (`OPEN/COMPLETED/CANCELLED`), `createdAt` | Owner/officer read; officer create OPEN |
| `interestRates/{termMonths}` | `termMonths`, `annualPercent`, `updatedAt` | Signed-in read; officer update within 0–30% |
| `branches/{id}` | `name`, `address`, `latitude`, `longitude` | Signed-in read; trusted backend write |
| `biometricPrivate/{uid}` | Private material metadata/storage reference | No mobile-client read or write. Trusted backend only. Never place face data in a summary |
| `accounts/{id}` | `ownerUid`, `number`, `balanceMinor`, `status` | Owner/officer read; trusted backend write |
| `savings/{id}` | `ownerUid`, `principalMinor`, `status`, `termMonths`, `maturesAt` | Owner/officer read; trusted backend write |
| `loans/{id}` | `ownerUid`, `outstandingMinor`, `status`, `dueAt` | Owner/officer read; trusted backend write |
| `transactions/{id}` | `ownerUid`, `type`, `status`, `amountMinor`, `createdAt`, `idempotencyKey`, `actorUid`, `deviceId` | Owner/officer read; trusted backend write |
| `notifications/{id}` | `ownerUid`, `title`, `body`, `read`, `createdAt` | Owner/officer read; owner can change `read` only |

Trusted money commands must enforce idempotency, authorization, OTP/face verification and atomic ledger updates before writing `accounts`, `savings`, `loans` and `transactions`. The current production gateway fails closed until that endpoint exists. `COUNTER_DEPOSIT` and `COUNTER_WITHDRAWAL` are officer transactions. Customer savings withdrawal transfers into a chosen checking account. There is no VNPay deposit command and no customer cash-withdrawal command.

Migration is pending the decision in `MAV_BANK_REBUILD_PLAN.md` §11. The legacy seed and data are not silently mapped to these collections.
The legacy rules tests remain as historical coverage and are not compatible with the rebuild rules; `npm test` in `firebase/rules-test` runs the rebuild rules suite.
