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

## Pack

One pack of a product, or a parcel on its way to a shop. Three notations:

- **GS1** in Data Matrix, Code 128, GS1 DataBar and QR: fields named by a number, one after the
  other. `gs1Lengths` in the tables says how long a field is; all others end at the control character
  29. The whole code must consist of known fields, with a product number (01, 02) or a shipment
  number (00) whose check digit is right. In a QR code, there must be a second field.
- **PPN** in Data Matrix, on older German medicine: `[)>`, then `9N` the PPN, `8P` the product
  number, `1T` the batch, `D` or `16D` the expiry date, `S` the serial number.
- **PZN** in Code 39: `-` and eight digits.

Then:

- The expiry date (17), else "best before" (15), is the title. Day 0 is the last day of the month.
  Years are 20xx. A date in the past is unusual.
- The German medicine number (PZN) is also read from 710 and from product numbers that start with
  04150. A code never holds the name of the medicine or how to take it, and the label says no more.
- The reminder is an entry in the calendar on that day, with an alarm at 9:00 two weeks before, else
  the day before, else on the day. The person sees and saves it in the form of the system. The form
  of Android takes no alarm, so there the entry itself is at 9:00 on the day of the reminder.
- A link that carries the same fields (`/01/…/10/…?17=…`) stays a link and shows them as details.

## Link

Starts with `http://` or `https://`, in any case, and has no space in it. Anything else, also
`www.…`, is text.

- **Site:** the public ending of the host and one part more, by the Public Suffix List
  ([`public-suffixes.txt`](public-suffixes.txt)): `shop.co.uk`, `muster.github.io`.
- A name with other letters is shown in them, unless it has signs that are neither letters nor
  digits: then it stays in its code, `xn--…`.
- **Prefix:** what stands before the site is named, unless it is an everyday word (`www`) or has two
  letters (`de`).
- **Trackers:** known parameters are removed; all others stay exactly as they are.
- **Unusual:** a Cyrillic or Greek letter that looks Latin, in a word that also has Latin letters or
  has only such letters; a sign-in name before `@`; a number instead of a name.
- A short link is named as such. The app never follows it.

## Payment

**EPC QR code:** line 1 is `BCD`, line 4 `SCT`, line 6 the name, 7 the IBAN, 8 the amount (`EUR184.50`),
10 or 11 the reference. Only the first seven lines must exist.

**Swiss QR-bill:** line 1 is `SPC`, line 4 the IBAN, 6 the name, 19 the amount, 20 the currency, 29 the
reference, 30 the message.

**SPD** (Czech Republic, Slovakia): `SPD*1.0*` and the fields `ACC`, `AM`, `CC`, `RN`, `MSG`, `X-VS`.

Unusual: wrong check digits in the
IBAN, or an amount that can't be read.

## Wi-Fi

`WIFI:` with the fields `S` (name, required), `P` (password), `T` (security) and `H` (hidden). A
backslash keeps the next character. The password is hidden until asked for. Networks that ask for a
user (EAP) can't be joined from the app, so the password is copied. Android before 11 can't take over
a network from an app, and none can with WEP: then the password is copied and the settings open.

## Contact

vCard or MECARD, with a name, a company, a phone number or a mail address.

## Event

iCalendar with a `VEVENT` that has a start. Only the first one is read. A time without a zone is the
time on the phone. Whole days end on the day before `DTEND`. A repetition is named, not taken over.

## Medication plan

The German plan on paper (BMP), XML in a Data Matrix: `P` the person, `A` who printed it and when, and
for each medicine `M` the name `a` (else the substance `w` of its first `W`, else the PZN `p`), the
doses `m`, `d`, `v`, `h` (morning, noon, evening, night), or `t` in words, the hint `i` and the reason
`r`. Each time of day can become a daily entry in the calendar. The plan holds no hours, so 8, 12, 18
and 22 are only a first guess in the form.

## Prescription

The German E-Rezept: JSON with `urls` like `Task/…/$accept?ac=…`. The code is a key and holds no
medicine.

## Boarding pass

IATA BCBP, format M: every field has a fixed place. The date is only the number of a day; the year is
the one that puts it nearest to today. The booking code is hidden until asked for.

## Receipt

The Austrian code (RKSV, `_R1-…`) and the German one (`V0;…;Kassenbeleg-V1;…`). The amounts for each
tax rate are added up. The signature is not checked, and the label says so.

## Phone, message, mail, place

`tel:`, `sms:`, `SMSTO:`, `mailto:`, `MATMSG:`, `geo:`. Unusual: a number with `*` or `#`, which is only
copied, never dialled; a number of up to six digits, which can cost more. In `SMSTO:number:text`, a `?`
belongs to the text.

## One-time password, eSIM

`otpauth://` with a secret, and `LPA:1$address$code`. The secret is hidden until asked for.

## Smart home device

The code that adds a device to a home: Matter (`MT:` and at least 19 signs, base 38) and HomeKit
(`X-HM://`, nine signs in base 36 and an ID). Both hold the setup code that is also printed on the
device. It is worked out from the code, shown in the same groups, hidden until asked for, and copied
for the app of the smart home. A code with another version, or with a number that can't be, is text.

## Text

Everything else, on one line, without signs that turn the direction of writing. A parcel number (UPU S10) with the right check digit names its
country. An address for another app, such as `bitcoin:`, is only shown.

## Private

Payments, Wi-Fi, medication plans, prescriptions, boarding passes, one-time passwords, eSIMs, smart
home devices, and text that starts like one of them, like a train ticket or like an ID card. Private codes are kept
only when pinned and are covered in the list. On iOS, a copy of one stays on the phone and ends after
ten minutes. On Android it is marked as sensitive, which hides its preview; there is no end to set.
