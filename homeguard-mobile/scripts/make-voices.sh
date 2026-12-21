#!/bin/bash
# Creates the spoken reminder sounds in assets/sounds. Needs macOS with the Hindi voice "Lekha", and ffmpeg.
# The words never say that something is on or off, because HomeGuard cannot know that.
set -euo pipefail
cd "$(dirname "$0")/.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p assets/sounds

# Two rising notes, twice, before the words.
ffmpeg -v error -y -f lavfi -i "aevalsrc='0.5*sin(2*PI*t*if(lt(mod(t,0.5),0.25),880,1175))*exp(-5*mod(t,0.25))':d=1:s=44100" "$work/chime.wav"

make_voice() {
  say -v Lekha -r 150 -o "$work/$1.aiff" "$2"
  ffmpeg -v error -y -i "$work/chime.wav" -i "$work/$1.aiff" -filter_complex \
    "[1]aresample=44100,silenceremove=start_periods=1:start_threshold=-50dB,loudnorm=I=-12:TP=-1,aresample=44100[v];[0][v]concat=n=2:v=0:a=1,apad=pad_dur=0.8" \
    -ac 1 "$work/$1.wav"
  # Repeats for one minute. Android plays a notification sound once, however long it is.
  ffmpeg -v error -y -stream_loop -1 -i "$work/$1.wav" -t 60 -ac 1 -b:a 64k "assets/sounds/$1.mp3"
}

make_voice voice_milk "दूध उबल गया होगा। कृपया गैस चेक कीजिए।"
make_voice voice_tea "चाय बन गई होगी। कृपया गैस चेक कीजिए।"
make_voice voice_food "खाना पक गया होगा। कृपया गैस चेक कीजिए।"
make_voice voice_geyser "कृपया गीज़र चेक कीजिए। कहीं चालू तो नहीं रह गया?"
make_voice voice_iron "कृपया इस्त्री चेक कीजिए। कहीं चालू तो नहीं रह गई?"
make_voice voice_heater "कृपया हीटर चेक कीजिए। कहीं चालू तो नहीं रह गया?"
make_voice voice_washing "कपड़े धुल गए होंगे। कृपया वॉशिंग मशीन चेक कीजिए।"
make_voice voice_gas "कृपया गैस चेक कीजिए। कहीं चालू तो नहीं रह गई?"
make_voice voice_reminder "रिमाइंडर का समय हो गया। कृपया जाकर चेक कीजिए।"
