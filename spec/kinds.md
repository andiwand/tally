# How each kind is read

Both apps follow these rules and are tested against [`examples.json`](examples.json). The lists
(trackers, look-alike letters, countries and so on) are in [`tables.json`](tables.json), which both
apps ship. The first kind that matches wins, in this order.

## Product number

Digits in an EAN-13, EAN-8, UPC-A, UPC-E or ITF-14 code. The same digits in another code are text.

- The last digit checks the others. UPC-E is checked in its long form, UPC-A.
- An EAN-13 that starts with 0 is shown as UPC-A, without the 0.
- The first three digits say who issued the number: a country, a book (978, 979), a magazine (977),
  a coupon, or the shop itself. A country is where the number was issued, not where the product was
  made, and the label says so.

## Link

Starts with `http://` or `https://`, in any case, and has no space in it. Anything else, also
`www.…`, is text.

- **Site:** the last two parts of the host, or three after an ending such as `co.uk`, or one more
  than a shared host such as `github.io`. This is a short rule, not the full Public Suffix List.
- A name with other letters is shown in them, unless it has signs that are neither letters nor
  digits: then it stays in its code, `xn--…`.
- **Prefix:** what stands before the site is named, unless it is an everyday word (`www`) or has two
  letters (`de`).
- **Trackers:** known parameters are removed; all others stay exactly as they are.
- **Unusual:** a Cyrillic or Greek letter that looks Latin, in a word that also has Latin letters or
  has only such letters; a sign-in name before `@`; a number instead of a name.
- A short link is named as such. The app never follows it.

## Payment

EPC QR code: line 1 is `BCD`, line 4 `SCT`, line 6 the name, 7 the IBAN, 8 the amount (`EUR184.50`),
10 or 11 the reference. Only the first seven lines must exist. Unusual: wrong check digits in the
IBAN, or an amount that can't be read.

## Wi-Fi

`WIFI:` with the fields `S` (name, required), `P` (password), `T` (security) and `H` (hidden). A
backslash keeps the next character. The password is hidden until asked for. Networks that ask for a
user (EAP) can't be joined from the app, so the password is copied.

## Contact

vCard or MECARD, with a name, a company, a phone number or a mail address.

## Text

Everything else, on one line, without signs that turn the direction of writing. A parcel number (UPU S10) with the right check digit names its
country. An address for another app, such as `tel:`, is only shown.

## Private

Payments, Wi-Fi, and text that starts like a payment or a one-time password. Private codes are kept
only when pinned and are covered in the list. Copying one stays on the phone and ends after ten
minutes.
