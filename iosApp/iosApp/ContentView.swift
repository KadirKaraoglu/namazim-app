import SwiftUI

// Geçici giriş ekranı. iOS sürümünde uygulama ekranları sharedUI'daki Compose kodundan gelecek (G-166).
struct ContentView: View {
    var body: some View {
        Text("Namazım")
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}
