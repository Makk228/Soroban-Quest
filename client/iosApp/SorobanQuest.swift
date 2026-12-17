import SorobanMobile
import SwiftUI

@main
struct SorobanQuest: App {
    var body: some Scene {
        WindowGroup {
            QuestView()
                .ignoresSafeArea()
                .preferredColorScheme(.light)
        }
    }
}

private struct QuestView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosAppKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
