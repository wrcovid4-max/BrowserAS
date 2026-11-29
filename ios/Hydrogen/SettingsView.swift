import SwiftUI

struct HydrogenSettingsView: View {
    @EnvironmentObject private var browser: BrowserStore
    @Environment(\.dismiss) private var dismiss
    @State private var newRulePattern = ""
    @State private var selectedRuleProfile = ""
    @State private var ruleOpenInNewTab = false
    var body: some View {
        List {
            Section {
                Picker("Appearance", selection: $browser.themeMode) {
                    Text("System").tag("system")
                    Text("Light").tag("light")
                    Text("Dark").tag("dark")
                }
                .onChange(of: browser.themeMode) { browser.persist() }
            } header: { Label("Appearance", systemImage: "paintpalette") } footer: {
                Text("The browser interface follows this appearance. Website pages retain their own colours and themes.")
            }
            Section {
                Toggle("Strict HTTPS", isOn: $browser.strictHTTPS).onChange(of: browser.strictHTTPS) { browser.persist() }
                NavigationLink("Certificate and connection information") { HydrogenSecurityView().environmentObject(browser) }
            } header: { Label("Security", systemImage: "lock.shield") } footer: {
                Text("WKWebView uses Apple WebKit and the operating system trust store. Invalid server certificates are not bypassed.")
            }
            Section {
                Toggle("Enable Air Traffic Control", isOn: $browser.atcEnabled).onChange(of: browser.atcEnabled) { browser.persist() }
                TextField("Domain pattern (example.com)", text: $newRulePattern)
                    .textInputAutocapitalization(.never).autocorrectionDisabled()
                Picker("Destination Profile", selection: $selectedRuleProfile) {
                    ForEach(browser.profiles) { profile in Text(profile.name).tag(profile.id) }
                }
                Toggle("Open matching links in a new tab", isOn: $ruleOpenInNewTab)
                Button("Add routing rule", systemImage: "plus") {
                    let target = selectedRuleProfile.isEmpty ? (browser.profiles.first?.id ?? browser.activeProfileID) : selectedRuleProfile
                    let pattern = newRulePattern.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !pattern.isEmpty {
                        browser.routingRules.append(RoutingRule(pattern: pattern, profileID: target, openInNewTab: ruleOpenInNewTab))
                        newRulePattern = ""
                        browser.persist()
                    }
                }
                .disabled(newRulePattern.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                ForEach($browser.routingRules) { $rule in
                    Toggle(rule.pattern, isOn: $rule.enabled)
                }
            } header: { Label("Air Traffic Control", systemImage: "arrow.triangle.branch") } footer: {
                Text("Routes matching domains to the selected Profile. Switching browsing identities requires an explicit action.")
            }
            Section {
                Label("Music", systemImage: "music.note")
                Label("Navigation", systemImage: "map")
                Label("Documents & writing", systemImage: "doc.text")
                Label("Password manager", systemImage: "key")
                Text("iOS does not let third-party apps enumerate every installed app or silently assign arbitrary defaults. Links are handed to the system; Password AutoFill is managed in iOS Settings.")
                    .font(.footnote).foregroundStyle(.secondary)
            } header: { Label("Default apps", systemImage: "app") }
            Section {
                ForEach(browser.profiles) { profile in
                    HStack {
                        Text(profile.name)
                        Spacer()
                        if profile.id == browser.activeProfileID { Image(systemName: "checkmark").foregroundStyle(.tint) }
                    }
                    .contentShape(Rectangle()).onTapGesture { browser.switchProfile(profile.id) }
                }
                Button("Add Profile", systemImage: "plus") { browser.addProfile(name: "Profile \(browser.profiles.count + 1)") }
            } header: { Label("Profiles", systemImage: "person.crop.circle") }
        }
        .onAppear { if selectedRuleProfile.isEmpty { selectedRuleProfile = browser.activeProfileID } }
        .onChange(of: browser.routingRules) { browser.persist() }
        .navigationTitle("Settings")
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } } }
    }
}

struct HydrogenSecurityView: View {
    @EnvironmentObject private var browser: BrowserStore
    var body: some View {
        List {
            Section("Connection security") {
                LabeledContent("Website", value: browser.activeTab.flatMap { URL(string: $0.url)?.host } ?? "No page")
                LabeledContent("Connection", value: browser.activeTab?.url.hasPrefix("https://") == true ? "HTTPS" : "Not HTTPS")
                Text(browser.activeTab?.url.hasPrefix("https://") == true ? "WebKit validates the TLS connection using the system trust store." : "This page is not using an HTTPS connection.")
                    .font(.footnote).foregroundStyle(.secondary)
            }
            Section("Certificate chain") {
                Text(browser.certificateSummary).textSelection(.enabled).font(.system(.footnote, design: .monospaced))
            }
        }
        .navigationTitle("Security")
    }
}
