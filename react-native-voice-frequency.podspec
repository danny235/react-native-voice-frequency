Pod::Spec.new do |s|
  s.name         = "VoiceFrequency"
  s.version      = "0.1.0"
  s.summary      = "Real-time audio level monitoring for React Native"
  s.description  = "Real-time audio level monitoring for React Native"
  s.homepage     = "https://github.com/danny235/react-native-voice-frequency"
  s.license      = "MIT"
  s.authors      = { "Daniel Barima" => "danielbarima235@gmail.com" }
  s.platforms    = { :ios => "13.4" }
  s.source       = { :git => "https://github.com/danny235/react-native-voice-frequency.git", :tag => "#{s.version}" }

  s.source_files = "ios/**/*.{h,m,mm,swift}"

  s.dependency "React-Core"
  
  # Don't use install_modules_dependencies to avoid issues
  # Just use React-Core dependency
end