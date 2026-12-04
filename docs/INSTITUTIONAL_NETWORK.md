# Campus Flow Institutional Network

This guide explains how a college or other institution can organise its people and departments inside Campus Flow.

## What it provides
- A separate institutional workspace for every college, university, school, institute, or tutorial organisation.
- Dynamic departments/branches; the list is created by each institution and is not hard-coded.
- Institution Admin, HOD, Department Admin, Faculty, and Student roles.
- Department-scoped invitations and private institutional channels.
- Server-controlled role assignment and single-use invitations that expire after seven days.

## Setup for the institution admin
1. Deploy Campus Flow using a Firebase project owned by your institution (see the root README's Independent deployment section).
2. Sign in with a verified email account.
3. Open Institutional Network and choose Create Institution.
4. Enter the official institution name and type.
5. Add every department/branch and its short code.
6. Invite each HOD using the HOD's correct email and department.
7. Invite department admins, faculty, and students. Share each generated invitation token privately with its recipient.

## HOD and department admin
1. Install the institution's Campus Flow app build.
2. Sign in with the exact email address that received the invitation.
3. Open Join Institution and enter the invitation token.
4. Confirm the institution, role, and department.
5. Use the department workspace for notices and authorised communication.

An HOD can invite faculty and students to their own department. Only the Institution Admin can assign HOD, Department Admin, or Institution Admin roles.

## Faculty and student joining
1. Receive an invitation from the Institution Admin or your department HOD.
2. Sign in with the invited email address.
3. Enter the invitation token in Join Institution.
4. Confirm the assigned department and role.

## Firebase deployment
From the repository root, after selecting your own Firebase project:

```bash
firebase deploy --only firestore:rules,functions
```

The updated rules and functions must be deployed to the Firebase project used by the app. A GitHub commit does not automatically update a deployed Firebase backend. Keep invitation tokens private.

## Security model
- Institution records: institutions/{institutionId}
- Departments: institutions/{institutionId}/departments/{departmentId}
- Members: institutions/{institutionId}/members/{uid}
- Private channel messages: institutions/{institutionId}/channels/{channelId}/messages/{messageId}
- Invitations: institution_invites/{sha256(token)}
- Client-side writes to institution membership, departments, and invitation records are denied. Callable Cloud Functions verify the signed-in email and role before changing them.
- Institution roles are separate from the global Campus Flow maintainer/admin role.
- Each institution must operate its own Firebase project, keys, billing, and hosting.

## Important rollout status
The backend schema, callable operations, Firestore rules, and an initial Android management screen with app navigation are now included. The current screen supports institution creation, department creation, invitation generation, and joining by token. End-to-end Android build/testing, department channel messaging UI, and production Firebase deployment remain outstanding before a production-ready release.