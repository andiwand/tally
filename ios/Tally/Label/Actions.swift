import Contacts
import ContactsUI
import EventKitUI
import NetworkExtension
import SwiftUI
import UniformTypeIdentifiers

enum Clipboard {
    /// What is private stays on this phone and is gone after ten minutes.
    @MainActor static func copy(_ text: String, isPrivate: Bool) {
        UIPasteboard.general.setItems(
            [[UTType.utf8PlainText.identifier: text]],
            options: isPrivate ? [.localOnly: true, .expirationDate: Date.now.addingTimeInterval(600)] : [:])
    }
}

enum WebSearch {
    /// Searches with the search engine chosen in the settings of Safari.
    @MainActor static func open(_ words: String) async {
        let query = words.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? words
        if await UIApplication.shared.open(URL(string: "x-web-search://?\(query)")!) { return }
        await UIApplication.shared.open(URL(string: "https://duckduckgo.com/?q=\(query)")!)
    }
}

enum WifiJoiner {
    /// iOS asks before it joins. Returns what to tell the person, or nil when there is nothing.
    @MainActor static func join(_ wifi: Wifi) async -> String? {
        let network =
            if let password = wifi.password {
                NEHotspotConfiguration(ssid: wifi.name, passphrase: password, isWEP: wifi.security == "WEP")
            } else {
                NEHotspotConfiguration(ssid: wifi.name)
            }
        network.hidden = wifi.isHidden
        do {
            try await NEHotspotConfigurationManager.shared.apply(network)
            return String(localized: "The network is set up on this phone.")
        } catch let error as NSError where error.domain == NEHotspotConfigurationErrorDomain {
            switch NEHotspotConfigurationError(rawValue: error.code) {
            case .userDenied: return nil
            case .alreadyAssociated: return String(localized: "This phone is already on the network.")
            default: return failure
            }
        } catch {
            return failure
        }
    }

    private static var failure: String {
        String(localized: "iOS could not set up the network. Copy the password and join in Settings.")
    }
}

/// The form of iOS for a new contact, filled in. Nothing is saved until the person does.
struct ContactSheet: UIViewControllerRepresentable {
    let card: ContactCard
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UINavigationController {
        let form = CNContactViewController(forNewContact: card.contact)
        form.contactStore = CNContactStore()
        form.delegate = context.coordinator
        return UINavigationController(rootViewController: form)
    }

    func updateUIViewController(_ controller: UINavigationController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator { dismiss() } }

    final class Coordinator: NSObject, CNContactViewControllerDelegate {
        let done: () -> Void

        init(done: @escaping () -> Void) { self.done = done }

        func contactViewController(
            _ viewController: CNContactViewController, didCompleteWith contact: CNContact?
        ) { done() }
    }
}

/// The form of iOS for a new calendar entry, filled in. The app needs no access to the calendar and
/// never sees what is in it. Nothing is saved until the person does.
struct CalendarSheet: UIViewControllerRepresentable {
    let entry: CalendarEntry
    var saved: () -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> EKEventEditViewController {
        let store = EKEventStore()
        let event = EKEvent(eventStore: store)
        event.title = entry.title
        event.isAllDay = entry.isAllDay
        event.timeZone = entry.isAllDay ? nil : entry.zone ?? .current
        event.startDate = entry.start
        event.endDate = entry.end
        event.location = entry.place.isEmpty ? nil : entry.place
        event.notes = entry.notes.isEmpty ? nil : entry.notes
        if let alarm = entry.alarm { event.addAlarm(EKAlarm(relativeOffset: alarm)) }
        if entry.repeatsDaily {
            event.addRecurrenceRule(EKRecurrenceRule(recurrenceWith: .daily, interval: 1, end: nil))
        }
        let form = EKEventEditViewController()
        form.eventStore = store
        form.event = event
        form.editViewDelegate = context.coordinator
        return form
    }

    func updateUIViewController(_ controller: EKEventEditViewController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator { isSaved in
            if isSaved { saved() }
            dismiss()
        }
    }

    final class Coordinator: NSObject, @preconcurrency EKEventEditViewDelegate {
        let done: (Bool) -> Void

        init(done: @escaping (Bool) -> Void) { self.done = done }

        @MainActor func eventEditViewController(
            _ controller: EKEventEditViewController, didCompleteWith action: EKEventEditViewAction
        ) { done(action == .saved) }
    }
}

extension ContactCard: Identifiable {
    var id: String { title }

    var contact: CNContact {
        let contact = CNMutableContact()
        if givenName.isEmpty, familyName.isEmpty {
            let words = fullName.split(separator: " ")
            contact.givenName = words.dropLast().joined(separator: " ")
            contact.familyName = words.last.map(String.init) ?? ""
        } else {
            contact.givenName = givenName
            contact.familyName = familyName
        }
        contact.organizationName = organization
        contact.phoneNumbers = phones.map {
            CNLabeledValue(label: CNLabelPhoneNumberMain, value: CNPhoneNumber(stringValue: $0))
        }
        contact.emailAddresses = mails.map { CNLabeledValue(label: nil, value: $0 as NSString) }
        contact.urlAddresses = websites.map { CNLabeledValue(label: nil, value: $0 as NSString) }
        if let address {
            let postal = CNMutablePostalAddress()
            postal.street = address.street
            postal.city = address.city
            postal.state = address.region
            postal.postalCode = address.postalCode
            postal.country = address.country
            contact.postalAddresses = [CNLabeledValue(label: nil, value: postal)]
        }
        return contact
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}
