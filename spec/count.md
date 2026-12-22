# Count

- Scan and Count are two modes of the camera. Counting opens nothing and keeps nothing in Recent.
- A code counts when it comes into view. One that the camera lost for up to 1.5 seconds and that comes
  back near the same place is still the same one. The next of the same kind has to leave the view
  first, or lie beside it.
- A tap on a tag adds one more. In a photo, every code counts once.
- A line stands for a product: its product number, whatever code it is in, else the PZN, else the text.
- A pack with a serial number, or a parcel, counts only once in a list.
- Private codes ([kinds.md](kinds.md)) are not counted.
- The list stays until it is deleted, in a file like the one of [Recent](recent.md). At 0, a line goes.
- **Names:** what the user calls a product, at most 60 characters. A name shows up on tags, labels, in
  Recent and in lists. It stays when a list is deleted, until it is deleted itself.
- **CSV:** name, code, kind, number, in UTF-8 with a byte order mark. A semicolon separates the columns
  where the decimal sign is a comma. A cell that could start a formula gets a `'` in front.
