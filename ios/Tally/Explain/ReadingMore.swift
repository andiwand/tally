import Foundation

/// The words for travel, events, receipts, people to reach and keys.
extension Reading {
    init(_ pass: BoardingPass, today: Day) {
        let first = pass.flights[0]
        let route = ([first.from] + pass.flights.map(\.to)).joined(separator: " → ")
        kind = String(localized: "Boarding pass")
        icon = "airplane"
        title = route
        tag = Self.cut(route)
        tagDetail = Self.cut(first.number, to: 18)
        note = String(localized: "Whoever has the name and the booking code can often change the booking.")
        var entries: [CalendarEntry] = []
        for flight in pass.flights {
            let day = flight.day(near: today)
            let date = day.map { $0.date.formatted(date: .abbreviated, time: .omitted) }
            let seat = flight.seat.isEmpty ? nil : String(localized: "Seat \(flight.seat)")
            rows.append(
                Row(
                    name: flight.number,
                    value: [flight.from + " → " + flight.to, date, seat].compactMap { $0 }.joined(separator: ", ")))
            if let day {
                let title = "\(flight.number), \(flight.from) → \(flight.to)"
                var entry = CalendarEntry(label: title, title: title, start: day.date, isAllDay: true)
                entry.notes = seat ?? ""
                entries.append(entry)
            }
        }
        rows.append(Row(name: String(localized: "Passenger"), value: pass.passenger))
        if !first.booking.isEmpty {
            rows.append(Row(name: String(localized: "Booking code"), value: first.booking, isSecret: true))
        }
        copyText = rows.map { $0.name + ": " + $0.value }.joined(separator: "\n")
        action = entries.isEmpty ? .copy(copyText) : .addToCalendar(entries)
        actionName = entries.isEmpty ? String(localized: "Copy text") : String(localized: "Add to calendar")
        isPrivate = true
        cover = first.number + " · " + route
    }

    init(_ event: Event) {
        kind = String(localized: "Event")
        icon = "calendar"
        title = event.title.isEmpty ? kind : Self.cut(event.title, to: 60)
        tag = Self.cut(title)
        let start = event.start
        tagDetail = start.date.formatted(.dateTime.day().month(.abbreviated))
        note = String(localized: "An entry for a calendar. Nothing is saved until you add it.")
        func text(_ date: Date) -> String {
            date.formatted(date: .long, time: start.hasTime ? .shortened : .omitted)
        }
        rows = [
            Row(name: String(localized: "Start"), value: text(start.date)),
            Row(name: String(localized: "End"), value: event.end.map { $0 == start.date ? "" : text($0) } ?? ""),
            Row(name: String(localized: "Place"), value: event.place),
            Row(name: String(localized: "Notes"), value: event.notes),
            Row(
                name: String(localized: "Repeats"),
                value: event.repeats ? String(localized: "Yes. How often has to be set in the calendar.") : ""),
        ].filter { !$0.value.isEmpty }
        if let zone = start.zone, zone.secondsFromGMT(for: start.date) != TimeZone.current.secondsFromGMT(for: start.date) {
            rows.insert(
                Row(name: String(localized: "Time zone"), value: String(localized: "Shown in the time of this phone")),
                at: 1)
        }
        copyText = ([title] + rows.map { $0.name + ": " + $0.value }).joined(separator: "\n")
        var entry = CalendarEntry(
            label: title, title: title, start: start.date,
            // The form needs an end. One hour is what iOS takes as well.
            end: event.end ?? start.date.addingTimeInterval(start.hasTime ? 3600 : 0), isAllDay: !start.hasTime)
        entry.zone = start.zone
        entry.place = event.place
        entry.notes = event.notes
        action = .addToCalendar([entry])
        actionName = String(localized: "Add to calendar")
        isPrivate = false
    }

    init(_ receipt: Receipt, code: Code) {
        kind = String(localized: "Receipt")
        icon = "receipt"
        title = receipt.total.formatted(.currency(code: "EUR"))
        tag = Self.cut(title)
        tagDetail = kind
        let country = Locale.current.localizedString(forRegionCode: receipt.region) ?? receipt.region
        note = String(
            localized: "Signed by a cash register, by the rules of this country: \(country). The signature isn’t checked here.")
        if let time = receipt.time {
            rows.append(
                Row(name: String(localized: "Date"), value: time.formatted(date: .long, time: .shortened)))
        }
        rows.append(Row(name: String(localized: "Receipt number"), value: receipt.number))
        rows.append(Row(name: String(localized: "Cash register"), value: receipt.register))
        copyText = ([title] + rows.map { $0.name + ": " + $0.value }).joined(separator: "\n")
        action = .copy(copyText)
        actionName = String(localized: "Copy text")
        isPrivate = false
    }

    init(_ reach: Reach) {
        isPrivate = false
        let open: String
        switch reach {
        case .call(let number):
            kind = String(localized: "Phone number")
            icon = "phone"
            (title, copyText) = (number, number)
            open = String(localized: "Call")
            note = String(localized: "Nothing is called until you say so.")
        case .message(let number, let text):
            kind = String(localized: "Message")
            icon = "message"
            title = number
            copyText = [number, text].filter { !$0.isEmpty }.joined(separator: "\n")
            open = String(localized: "Write message")
            note = String(localized: "The message is ready to read before you send it.")
            if !text.isEmpty { rows = [Row(name: String(localized: "Message"), value: text)] }
        case .mail(let address, let subject, let text):
            kind = String(localized: "Mail")
            icon = "envelope"
            (title, copyText) = (address, address)
            open = String(localized: "Write mail")
            note = String(localized: "The mail is ready to read before you send it.")
            rows = [
                Row(name: String(localized: "Subject"), value: subject),
                Row(name: String(localized: "Message"), value: text),
            ].filter { !$0.value.isEmpty }
        case .place(let latitude, let longitude, let name):
            let position = "\(latitude), \(longitude)"
            kind = String(localized: "Place")
            icon = "mappin.and.ellipse"
            title = name.isEmpty ? position : name
            copyText = position
            open = String(localized: "Open in Maps")
            note = String(localized: "A point on the map. Maps may load it from the internet.")
            if !name.isEmpty { rows = [Row(name: String(localized: "Position"), value: position)] }
        }
        tag = Self.cut(title)
        switch reach {
        case .call(let number), .message(let number, _):
            if Reach.isCommand(number) {
                note = String(localized: "With * or #, dialling it can change settings of the phone or the contract.")
                isUnusual = true
            } else if Reach.isShort(number) {
                note = String(localized: "A short number. Calls and messages to it can cost more.")
                isUnusual = true
            }
        default: break
        }
        if let url = reach.url {
            (action, actionName) = (.open(url), open)
        } else {
            (action, actionName) = (.copy(copyText), String(localized: "Copy number"))
        }
    }

    init(_ key: OneTimeKey) {
        kind = String(localized: "One-time password")
        icon = "key"
        title = key.issuer.isEmpty ? key.account : key.issuer
        if title.isEmpty { title = kind }
        tag = Self.cut(title)
        tagDetail = kind
        note = String(localized: "The key for the second step of a sign-in. Whoever has it can make the same codes.")
        if !key.account.isEmpty, key.account != title {
            rows.append(Row(name: String(localized: "Account"), value: key.account))
        }
        rows.append(Row(name: String(localized: "Key"), value: key.secret, isSecret: true))
        action = .open(key.url)
        actionName = String(localized: "Add to a password app")
        copyText = key.secret
        isPrivate = true
        cover = title
    }

    init(_ sim: SimCode, code: Code) {
        kind = "eSIM"
        icon = "simcard"
        title = String(localized: "A phone contract")
        tag = "eSIM"
        note = String(localized: "Puts a contract on a phone, in Settings under Mobile Service. It often works only once.")
        rows = [Row(name: String(localized: "Address"), value: sim.address)]
        if !sim.activation.isEmpty {
            rows.append(Row(name: String(localized: "Activation code"), value: sim.activation, isSecret: true))
        }
        action = .copy(code.payload)
        actionName = String(localized: "Copy code")
        copyText = code.payload
        isPrivate = true
        cover = sim.address
    }

    init(_ setup: SetupCode) {
        kind = String(localized: "Smart home device")
        icon = "house"
        title = String(localized: "A smart home device")
        tag = kind
        tagDetail = setup.standard
        note = String(
            localized:
                "Adds a device to a home, in the app of the smart home. Whoever has the code can set up the device.")
        rows = [
            Row(name: String(localized: "Setup code"), value: setup.number, isSecret: true),
            Row(name: String(localized: "Standard"), value: setup.standard),
        ]
        action = .copy(setup.number)
        actionName = String(localized: "Copy setup code")
        copyText = setup.number
        isPrivate = true
        cover = setup.standard
    }
}
