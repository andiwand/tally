# Recent

- A code is kept when its label opens. A tag alone keeps nothing.
- Reading a code again moves it to the top. Opening it from the list does not.
- An entry goes after 30 days (or 7, or 1), counted from the last reading, unless it is pinned.
- Private codes ([kinds.md](kinds.md)) are kept only while pinned.
- The search looks at everything a label says. Private codes are found only by what the list shows.
- Switched off, nothing new is kept but pins. What is already there stays until it is old or deleted.
- "Delete everything" also deletes pinned codes, and asks first.
- One file, never in a backup. iOS encrypts it while the phone is locked. On Android the app encrypts
  it with a key in the secure hardware, which from Android 15 on works only while the phone is
  unlocked. It holds the text of the code, its kind, the time and the pin; on iOS also a small
  picture of the code.
- A file that can't be read yet, because the phone is locked, is not overwritten.
