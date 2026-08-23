(function() {
    function jsLog(msg) {
        try { if (window.exobridge && exobridge.log) exobridge.log(msg); } catch(e) {}
    }

    window.addEventListener('error', function(e) {
        jsLog("JSERR " + e.message + " @" + (e.filename || "?") + ":" + e.lineno + ":" + e.colno);
    });
    window.addEventListener('unhandledrejection', function(e) {
        var reason = e && e.reason;
        jsLog("JSREJ " + ((reason && (reason.stack || reason.message)) || reason));
    });

    ["error","warn"].forEach(function(level) {
        var orig = console[level];
        console[level] = function() {
            jsLog("console." + level + ": " + Array.prototype.map.call(arguments, String).join(" "));
            if (orig) orig.apply(console, arguments);
        };
    });

    function ownIt(e) {
        const elementPrototype = e.__proto__;
        if(elementPrototype.modded) {
            console.log("already modded")
            return;
        }

       Object.defineProperty(elementPrototype,'src', {
            configurable: true,
            set: function(val) {   exobridge.setSrc(val);    },
            get: function()    {   return exobridge.getSrc();}
        });

        elementPrototype.load = function() { exobridge.load(); }

        elementPrototype.play = function()  {  exobridge.play();  }
        elementPrototype.pause = function() {  exobridge.pause(); }

        Object.defineProperty(elementPrototype,'autoplay', {
            configurable: true,
            set: function(val) { exobridge.setAutoplay(val);     },
            get: function()   { return exobridge.getAutoplay();  }
        });

        Object.defineProperty(elementPrototype,'duration', {
            configurable: true,
            get: function()   {
                const d = exobridge.getDuration();
                return d > 1e30 ? Infinity : d;
            }
        });

        Object.defineProperty(elementPrototype,'seekable', {
            configurable: true,
            get: function()   {
                const ranges = JSON.parse(exobridge.getSeekable());
                return {
                    length: 1,
                    0: ranges[0],
                    1: ranges[1],
                    start : function(i) {
                        return ranges[i || 0];
                    },
                    end : function(i) {
                        return ranges[(i || 0) + 1];
                    }
                };
            }
        });



        Object.defineProperty(elementPrototype,'currentTime', {
            configurable: true,
            get: function()   { return exobridge.getCurrentTime();  },
            set: function(val)   { exobridge.setCurrentTime(val); }
        });

        Object.defineProperty(elementPrototype,'seeking', {
            configurable: true,
            get: function()   { return exobridge.seeking()  }
        });

        const _removeAttributeFucntion = elementPrototype.removeAttribute;
        elementPrototype.removeAttribute = function() {
            if (arguments[0]==='src') {
                exobridge.tearDownExoplayer();
            }  else {
                _removeAttributeFucntion.apply(this,arguments);
            }
        }

        Object.defineProperty(elementPrototype,'ended', {
            configurable: true,
            get: function()   { return exobridge.ended()  }
        });

        Object.defineProperty(elementPrototype,'error', {
            configurable: true,
            get: function()   { return JSON.parse(exobridge.getMediaError())  }
        });

        elementPrototype.modded = true;
    }

    ownIt(document.createElement('video'));
    ownIt(document.createElement('source'));

    window.close = function() { exobridge.closeApp(); }

    if(!window.VideoDomBridge) {
        window.VideoDomBridge = {
            raiseEvent : function(event) {
                document.querySelectorAll('video').forEach((vid) => {
                    console.info("DISPATCH " + event)
                    vid.dispatchEvent( new Event(event) );
                });
             }
        }
    }

    //document.querySelector(".app").style.background="none";

    console.warn("LOADED>.....");
})();
