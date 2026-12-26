# Tags

- At most 22 characters: the site, the amount, the network, the name. Text is cut at its end, a site
  at its front, because its end says whose it is.
- A tag sits below its code, else above, else at its side. It never covers a code while there is
  another place, and it keeps its side while it can. When another tag is in the way, it goes one step
  further out.
- More than six codes: only the six nearest to the middle get tags.
- On Android, bars need two frames and a band of agreeing lines, because zxing-cpp can misread a line
  or two of small bars. In a photo, the reading with the taller band wins.
- On Android, a picture without bars gets a second look in black and white, each point compared with
  its surroundings: zxing-cpp misses thin bars on a label beside something dark, such as a bottle.
  It takes only EAN, UPC-A and Code 128, with three agreeing lines.
- A tag stays for 0.35 seconds after its code was last seen.
- The round button opens the label of a single code. With several, it freezes the picture.
- In the mode Count, a tag also shows how many were counted, "× 3". A tap on it adds one instead of opening
  the label, and the round button opens the list ([count.md](count.md)).
