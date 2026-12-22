import Foundation

/// The words for packs, medicine and prescriptions.
extension ProductPack {
    var rows: [Reading.Row] {
        func day(_ day: Day) -> String { day.date.formatted(date: .long, time: .omitted) }
        return [
            (isBestBefore ? String(localized: "Best before") : String(localized: "Expires"), expiry.map(day)),
            (String(localized: "Product number"), number),
            (String(localized: "Medicine number (PZN)"), pzn),
            (String(localized: "Shipment number"), shipment),
            (String(localized: "Batch"), batch),
            (String(localized: "Serial number"), serial),
            (String(localized: "Made on"), made.map(day)),
            (
                String(localized: "Weight"),
                weight.map { $0.formatted(.number.precision(.fractionLength(0...3))) + " kg" }
            ),
        ].compactMap { name, value in value.map { Reading.Row(name: name, value: $0) } }
    }
}

extension Reading {
    init(_ pack: ProductPack, code: Code, name: String?, today: Day) {
        kind =
            pack.pzn != nil
            ? String(localized: "Medicine pack")
            : pack.shipment != nil ? String(localized: "Shipment") : String(localized: "Product pack")
        icon = pack.pzn != nil ? "pills" : "shippingbox"
        let number = pack.number ?? pack.pzn.map { "PZN " + $0 } ?? pack.shipment ?? code.payload
        rows = pack.rows
        copyText = code.payload.replacing(String(Gs1.separator), with: " ")
        isPrivate = false
        action = .search(pack.pzn.map { "PZN " + $0 } ?? number)
        actionName = String(localized: "Search the web")

        if let expiry = pack.expiry {
            let long = expiry.date.formatted(date: .long, time: .omitted)
            let short = expiry.date.formatted(.dateTime.month(.abbreviated).year())
            title =
                pack.isBestBefore ? String(localized: "Best before \(long)") : String(localized: "Expires \(long)")
            tag = Self.cut(
                pack.isBestBefore ? String(localized: "Best before \(short)") : String(localized: "Expires \(short)"))
            tagDetail = name.map { Self.cut($0, to: 18) }
            rows.removeFirst()
            let left = expiry.days(since: today)
            let distance = Self.distance(left)
            if left < 0 {
                note = String(localized: "That was \(distance).")
                isUnusual = true
            } else {
                note = String(localized: "That is \(distance).")
                // The code does not say what is in the pack, only its number.
                let what = name ?? number
                action = .addToCalendar([
                    .expiry(
                        expiry,
                        title: pack.isBestBefore
                            ? String(localized: "Best before: \(what)") : String(localized: "Expires: \(what)"),
                        today: today)
                ])
                actionName = String(localized: "Remind me before")
            }
        } else {
            title = name ?? number
            tag = Self.cut(title)
            if pack.shipment != nil {
                note = String(localized: "The number of a parcel or pallet (SSCC). Only the sender and the carrier know more.")
                action = .copy(number)
                actionName = String(localized: "Copy number")
            } else {
                note = String(localized: "The code holds no expiry date and no name.")
            }
        }
        if let name, title != name { rows.insert(Row(name: String(localized: "Name"), value: name), at: 0) }
    }

    /// "in 14 weeks", "tomorrow", "3 days ago".
    static func distance(_ days: Int) -> String {
        let formatter = RelativeDateTimeFormatter()
        formatter.dateTimeStyle = .named
        var parts = DateComponents()
        switch abs(days) {
        case 0..<14: parts.day = days
        case 14..<120: parts.weekOfMonth = days / 7
        case 120..<730: parts.month = days / 30
        default: parts.year = days / 365
        }
        return formatter.localizedString(from: parts)
    }

    init(_ plan: MedicationPlan, today: Day) {
        kind = String(localized: "Medication plan")
        icon = "pills"
        title = String(localized: "\(plan.medicines.count) medicines")
        tag = Self.cut(kind)
        tagDetail = title
        note =
            plan.pages > 1
            ? String(localized: "Page \(plan.page) of \(plan.pages). The other pages have codes of their own.")
            : String(localized: "As the plan was on the day it was printed. The code doesn’t say what changed since.")
        rows = plan.medicines.map { medicine in
            let name = medicine.name.isEmpty ? medicine.pzn.map { "PZN " + $0 } ?? "?" : medicine.name
            let value = [medicine.schedule, medicine.hint, medicine.reason].filter { !$0.isEmpty }
            return Row(
                name: medicine.strength.isEmpty ? name : name + " " + medicine.strength,
                value: value.isEmpty ? "–" : value.joined(separator: "\n"))
        }
        rows.append(Row(name: String(localized: "For"), value: plan.person))
        rows.append(Row(name: String(localized: "Printed by"), value: plan.issuer))
        if let day = plan.printed {
            rows.append(
                Row(name: String(localized: "Printed on"), value: day.date.formatted(date: .long, time: .omitted)))
        }
        rows.removeAll { $0.value.isEmpty }
        copyText = rows.map { $0.name + ": " + $0.value.replacing("\n", with: ", ") }.joined(separator: "\n")
        let entries = MedicationPlan.Time.allCases.compactMap { time -> CalendarEntry? in
            let lines = plan.medicines.compactMap { medicine in
                medicine.doses[time].map { dose in
                    "\(dose) × \(medicine.name.isEmpty ? medicine.pzn.map { "PZN " + $0 } ?? "?" : medicine.name)"
                }
            }
            guard !lines.isEmpty else { return nil }
            let start = Day.calendar.date(byAdding: .hour, value: time.hour, to: today.date)!
            var entry = CalendarEntry(
                label: time.name, title: String(localized: "Medicine: \(time.name)"), start: start,
                end: start.addingTimeInterval(900))
            entry.notes = lines.joined(separator: "\n")
            entry.alarm = 0
            entry.repeatsDaily = true
            return entry
        }
        action = entries.isEmpty ? .copy(copyText) : .addToCalendar(entries)
        actionName = entries.isEmpty ? String(localized: "Copy text") : String(localized: "Add to calendar")
        isPrivate = true
        cover = String(localized: "Hidden, because it can be private")
    }

    init(_ prescription: Prescription, code: Code) {
        kind = String(localized: "Prescription")
        icon = "cross.case"
        title =
            prescription.count == 1
            ? String(localized: "A prescription") : String(localized: "\(prescription.count) prescriptions")
        tag = Self.cut(title)
        note = String(
            localized: "The code is the key, it doesn’t say what is prescribed. Whoever has it can collect the medicine.")
        action = .showCode
        actionName = String(localized: "Show the code large")
        copyText = code.payload
        isPrivate = true
        cover = String(localized: "Hidden, because it can be private")
    }
}

extension MedicationPlan.Time {
    var name: String {
        switch self {
        case .morning: String(localized: "Morning")
        case .noon: String(localized: "Noon")
        case .evening: String(localized: "Evening")
        case .night: String(localized: "Night")
        }
    }

    /// A first guess for the calendar. The plan does not say when.
    var hour: Int {
        switch self {
        case .morning: 8
        case .noon: 12
        case .evening: 18
        case .night: 22
        }
    }
}

extension MedicationPlan.Medicine {
    /// "Morning 1, evening 1", or the words of the plan.
    var schedule: String {
        let times = MedicationPlan.Time.allCases.compactMap { time in
            doses[time].map { time.name + " " + $0 }
        }
        return times.isEmpty ? freeDose : times.joined(separator: ", ")
    }
}
