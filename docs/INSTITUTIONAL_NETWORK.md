# Campus Flow Institutional Network

This guide explains how a college or other institution can organise its people and departments inside Campus Flow.

## What it provides
- A separate institutional workspace for every college, university, school, institute, or tutorial organisation.
- Dynamic departments/branches; the list is created by each institution and is not hard-coded.
- Institution Admin, HOD, Department Admin, Class Teacher/Mentor, Faculty/Lecturer, and Student roles.
- Class records assigned to departments; class teachers are invited against a specific class.
- Department-scoped invitations and private institutional channels.
- Server-controlled role assignment and single-use invitations that expire after seven days.

## Setup for the institution admin
1. Deploy Campus Flow using a Firebase project owned by your institution (see the root README's Independent deployment section).
2. Sign in with a verified email account.
3. Open Institutional Network and choose Create Institution.
4. Enter the official institution name and type.
5. Add every department/branch and its short code.
6. Invite each HOD using the HOD's correct email and department.
7. Create the department's classes/sections.
8. Invite department admins and faculty with their department ID.
9. Invite class teachers and students with both department and class IDs. Share each single-use invitation token privately with its recipient.

## HOD and department admin
1. Install the institution's Campus Flow app build.
2. Sign in with the exact email address that received the invitation.
3. Open Join Institution and enter the invitation token.
4. Confirm the institution, role, and department.
5. Use the department workspace for notices and authorised communication.

An HOD can create classes and invite faculty, class teachers, and students only within their own department. Class-teacher and student invitations must include a class ID belonging to that department. The app currently accepts manual department/class IDs; a visual class picker is not yet available. Only the Institution Admin can assign HOD, Department Admin, or Institution Admin roles.

## Faculty and student joining
1. Receive an invitation from the Institution Admin or your department HOD.
2. Sign in with the invited email address.
3. Enter the invitation token in Join Institution.
4. Confirm the assigned department and role.

## Firebase deployment
From the repository root, after selecting your own Firebase project:

```bash
firebase deploy --only firestore:rules,firestore:indexes,functions --project YOUR_FIREBASE_PROJECT_ID
```

The repository includes firebase.json and firestore.indexes.json. Configure the same Firebase project in the Android app, then deploy the rules, indexes and callable functions above. A GitHub commit does not automatically update a deployed Firebase backend. Keep invitation tokens private.

## Security model
- Institution records: institutions/{institutionId}
- Departments: institutions/{institutionId}/departments/{departmentId}
- Members: institutions/{institutionId}/members/{uid}
- Private channel messages: institutions/{institutionId}/channels/{channelId}/messages/{messageId}
- Invitations: institution_invites/{sha256(token)}
- Client-side writes to institution membership, departments, and invitation records are denied. Callable Cloud Functions verify the signed-in email and role before changing them.
- Institution roles are separate from the global Campus Flow maintainer/admin role.
- Each institution must operate its own Firebase project, keys, billing, and hosting.

## Current implementation and rollout status

The Android source includes server-verified membership lookup and role-based workspace routing; institution/department/class channel messaging; notice and event publishing; a separate study-material library with HTTPS-link publishing; an institution timetable with class schedule publishing; scoped people rosters; and department/class creation with single-use invitations. Student and class-teacher invitations require class assignment.

The backend source includes callable membership lookup, class/channel creation, invitation acceptance, FCM token registration, and push-notification triggers for new messages and announcements. Firestore rules scope member profiles, channels, announcements, study materials and schedules by institution, department and class. Composite indexes are included.

**Not yet complete or verified:** attendance is not integrated with institution memberships; a visual class picker is not available; class IDs are entered manually; Functions and Firestore configuration have not been deployed to a live institution Firebase project from this repository; push delivery and role-specific access have not been tested with real institution accounts; and the latest Android CI build is still being checked. Do not present this source as a production-ready college ERP until those rollout checks pass.
