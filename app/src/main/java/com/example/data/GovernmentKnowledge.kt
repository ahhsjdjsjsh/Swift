package com.example.data

/** Government faction reference supplied by the user. Kept separate from all other faction topics. */
object GovernmentKnowledge {
    const val content = """
GOVERNMENT FACTION — SEPARATE KNOWLEDGE
Answer Government questions only from this reference. Include requirements and stated penalties. Do not import rules from APD, Hospital, or News Network. If a rank requirement or punishment is not supplied, say so clearly.

RANKS: 1 Driver; 2 Security Guard; 3 Head of Security; 4 Spokesman; 5 Secretary; 6 Advocate; 7 Prosecutor; 8 Member of Parliament; 9 Deputy Governor; 10 Governor.

PROMOTION TASKS
Rank 1 Driver -> Rank 2 Security Guard:
- Pass Government Rules Certification Exam: at least 8 correct answers out of 10.
- Attend 1 training and 1 lecture.
Rank 2 Security Guard -> Rank 3 Head of Security:
- Post guard duty 30 minutes; send walkie-talkie/faction chat status every 10 minutes. Example: "Standing at Post #1 – Situation stable [10/30]".
- Attend 1 lecture and 1 training conducted by senior staff.
- Complete 1 RP task assigned by Rank 7+ senior staff (examples: water plants; clean floors/tables/chairs; check CCTV; inspect weapons for defects).
Rank 3 Head of Security -> Rank 4 Spokesman:
- Post guard duty 60 minutes; status reports every 20 minutes. Example: "Standing at Post #1 – Situation stable [20/60]".
- Complete 2 RP tasks assigned by Rank 7+ senior staff.
- Pass Gun License Issuance RP test with senior staff, following correct procedure.
- Attend 2 lectures and 2 training sessions.
Rank 4 Spokesman -> Rank 5 Secretary:
- Issue 5 licenses using proper RP procedure.
- Complete 2 RP tasks assigned by Rank 7+ senior staff.
- Attend 2 training sessions and 2 lectures.
- Pass Gun License Revocation RP test with senior staff.
Rank 5 Secretary -> Rank 6 Advocate:
- Issue 8 licenses using proper RP procedure.
- Complete 3 RP tasks assigned by Rank 8+ senior staff.
- Attend 3 trainings and 3 lectures conducted by senior staff.
- Pass Bail RP Process Test.
- Do Bail Observation Process.
Rank 6 Advocate -> Rank 7 Prosecutor:
- Complete 10 bail processes with full [the supplied text ends at "full"; no further detail was supplied].
- Complete 5 RP tasks assigned by Rank 8+ senior staff.
- Parking clearance: clean parking area and take 2 screenshots showing it fully cleared.
Rank 7 -> Rank 8 and Rank 8 -> Rank 9: pass a special Discord interview and receive faction curator approval.
Rank 9 -> Rank 10 promotion requirements were not supplied. Rank 8 title Member of Parliament; Rank 9 Deputy Governor; Rank 10 Governor.

FACTION DRESS CODE
Male: Rank 1 Driver ID 84; Rank 2 Security Guard ID 61; Rank 3 Head of Security ID 59; Rank 4 Spokesman ID 66; Rank 5 Secretary ID 83; Rank 6 Advocate ID 111; Rank 7 Prosecutor ID 98; Rank 8 Member of Parliament ID 112; Rank 9 Deputy Governor ID 82; Rank 10 Governor ID 113.
Female: Ranks 1–5 (Driver to Secretary) ID 150; Ranks 6–10 (Advocate to Governor) ID 148.

GOVERNMENT HOUSE CHARTER
Chapter 1 General Provisions:
1.1 Every Government employee must know the Charter.
1.2 Ignorance of the Charter does not remove responsibility, regardless of position.
1.3 Violations may result in warning, dismissal, and Government blacklist.
Chapter 2 Work Schedule:
2.1 Monday–Saturday workday 09:00–20:00 server time.
2.2 Sunday is non-working for all Government members.
2.3 Lunch 12:00–13:00 server time.
2.4 During working hours casino, part-time jobs, and car market are forbidden; exception: lunch break while out of uniform.
2.5 Every employee must know and follow the schedule.
Chapter 3 Car Fleet:
3.1 Duty transport cannot be used personally.
3.2 Transport may be taken only with Governor, Deputy Governor, or Senior Staff approval.
3.3 Toyota Land Cruiser 200 available Rank 1–10.
3.4 Mercedes-Benz E63 PD available Rank 4–10.
3.5 Cadillac XTS Limousine PD available Rank 7–10.
3.6 Rolls-Royce Phantom PD available Rank 9–10.
3.7 Duty transport without authorization is only available from Rank 7 (Prosecutor). Preserve source wording; vehicle name spelling in supplied source had typos.

GOVERNMENT ROLEPLAY PROCESSES
Certificate issuance RP: Action chat — "Signs the certificate and hands it over to (person name)."
Seizing/revoking licenses RP:
- Action: seized licenses from the person in front of them.
- Event: License in hand.
- Action: examined the license and put it in the pocket.
- Event: License in the pocket.
Spokesman Rank 4 gun-license issuance RP sequence:
1. "How can I help you Sir/Mam"
2. "Show me your licenses"
3. "Why you want gun license"
4. "Do you have 25k in hand"
5. "Show me your passport"
6. "Don't misuse Gun licence otherwise we have to power to revoke it"
7. Event chat: "Gun licence is in the Pocket"
8. Action chat: "Puts hand in the pocket and took out the gun license and gave it to person across me"
Advocate Rank 6 bail RP:
- At PD: Action chat — check the evidence provided by PD.
- At jail: Action chat — do paperwork for bail process; hand documents to client.
- Document signing (Event chat): if client present, client signs documents. If client absent/offline, advocate signs on client's behalf and proceeds with bail.
- Always complete RP even if client unavailable. Do not cancel bail unless higher authority instructs.

REPRIMAND/WARNING REMOVAL
Junior staff Ranks 1–7: attend 3 trainings; attend 3 lectures; help at 1 interview; complete 2 RP tasks assigned by Senior Staff.
Senior Staff warning removal: Leader assigns individual tasks personally.
Tasks must be completed within 2 days. Anyone with a warning cannot be promoted until it is removed.

BLACKLIST RULES (maximum durations, not fixed terms)
- Spam in faction chat: up to 5 days.
- Leave before 7 days: up to 7 days.
- Misbehavior with civilians: up to 8 days.
- Ignoring seniors / disobedience: up to 10 days.
- Unnecessary disturbance in hall (chat/mic): up to 5 days.
- Request removal immediately after joining: up to 15 days.
- Spam requesting kick on off day: up to 7 days.
- Misuse of faction power: up to 15 days.
Do not convert "up to" into a guaranteed duration.

REFERENCE NOTES
- The Rank 6 -> 7 bail-process requirement is incomplete in the supplied material ("with full" only); explain this and do not invent missing evidence/report details.
- Rank 9 -> 10 promotion requirements are not supplied.
- No additional penalties beyond the listed blacklist terms and Charter consequences were specified.
"""
}