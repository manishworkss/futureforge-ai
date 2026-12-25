import React, { useCallback, useState, useEffect, useRef } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ScrollArea } from '@/components/ui/scroll-area'
import { toast } from 'sonner'
import api, { getApiErrorMessage } from '@/lib/api'
import { motion, AnimatePresence } from 'framer-motion'
import { Send, User, Sparkles, Activity, Plus, MessageSquare, Trash2, History } from 'lucide-react'
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetTrigger } from '@/components/ui/sheet'
import ReactMarkdown from 'react-markdown'

interface ChatMessage {
  id: number;
  sessionId?: number;
  role: 'USER' | 'AI' | 'ASSISTANT' | 'MENTOR';
  content: string;
  createdAt: string;
}

interface ChatSession {
  id: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export const Chat = () => {
  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<number | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [mobileHistoryOpen, setMobileHistoryOpen] = useState(false);
  
  const scrollRef = useRef<HTMLDivElement>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  const handleSelectSession = useCallback(async (id: number) => {
    setActiveSessionId(id);
    setIsLoading(true);
    try {
      const response = await api.get(`/api/chat/sessions/${id}/messages`);
      setMessages(response.data.data || []);
    } catch {
      toast.error('Failed to load messages');
    } finally {
      setIsLoading(false);
    }
  }, []);

  const refreshSessions = useCallback(async () => {
    try {
      const response = await api.get('/api/chat/sessions');
      setSessions(response.data.data || []);
    } catch {
      toast.error('Failed to load chat history');
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    api.get('/api/chat/sessions')
      .then((response) => {
        if (cancelled) return;
        const data = response.data.data || [];
        setSessions(data);
        if (data.length > 0) {
          const firstId = data[0].id;
          setActiveSessionId(firstId);
          return api.get(`/api/chat/sessions/${firstId}/messages`).then((msgRes) => {
            if (!cancelled) setMessages(msgRes.data.data || []);
          });
        }
      })
      .catch(() => {
        if (!cancelled) toast.error('Failed to load chat history');
      });

    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTo({
        top: scrollRef.current.scrollHeight,
        behavior: 'smooth',
      });
    }
  }, [messages, isLoading]);

  const handleNewChat = () => {
    setActiveSessionId(null);
    setMessages([]);
  };

  const handleDeleteSession = async (id: number, e: React.MouseEvent) => {
    e.stopPropagation();
    try {
      await api.delete(`/api/chat/sessions/${id}`);
      if (activeSessionId === id) {
        handleNewChat();
      }
      refreshSessions();
      toast.success('Session deleted');
    } catch {
      toast.error('Failed to delete session');
    }
  };

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!input.trim() || isLoading) return;

    const userMessage = input.trim();
    setInput('');

    const tempId = Date.now();
    setMessages(prev => [...prev, {
      id: tempId,
      role: 'USER',
      content: userMessage,
      createdAt: new Date().toISOString()
    }]);

    setIsLoading(true);

    try {
      const response = await api.post('/api/chat/send', {
        content: userMessage,
        sessionId: activeSessionId
      });
      const aiMessage = response.data.data;
      setMessages(prev => [...prev, aiMessage]);

      if (!activeSessionId && aiMessage.sessionId) {
        setActiveSessionId(aiMessage.sessionId);
        refreshSessions();
      }
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Transmission failed'));
      setMessages(prev => prev.filter(m => m.id !== tempId));
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="relative h-full flex-1 min-h-0 flex flex-row w-full bg-white z-10 overflow-hidden">
      
      {/* Sidebar - Chat History */}
      <div className="w-72 border-r border-slate-200 bg-slate-50/70 hidden md:flex flex-col min-h-0 shrink-0">
        <div className="h-[76px] px-4 border-b border-slate-200 bg-white flex items-center shrink-0">
          <Button 
            onClick={handleNewChat} 
            className="w-full"
          >
            <Plus className="w-4 h-4" /> New Chat
          </Button>
        </div>
        <ScrollArea className="flex-1 min-h-0 px-3 py-4">
          <div className="space-y-2">
            <div className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-3 px-2">Recent Chats</div>
            {sessions.map(s => (
              <div 
                key={s.id} 
                onClick={() => handleSelectSession(s.id)} 
                className={`group flex items-center justify-between p-3 cursor-pointer rounded-xl transition-all ${
                  activeSessionId === s.id 
                    ? 'bg-white border border-cyan-200 shadow-sm' 
                    : 'hover:bg-white border border-transparent hover:border-slate-200 text-slate-600 hover:text-slate-900'
                }`}
              >
                <div className="flex items-center gap-3 overflow-hidden">
                  <MessageSquare className={`w-4 h-4 flex-shrink-0 ${activeSessionId === s.id ? 'text-cyan-600' : 'text-slate-400'}`} />
                  <div className={`truncate text-sm font-medium ${activeSessionId === s.id ? 'text-cyan-700' : ''}`}>
                    {s.title}
                  </div>
                </div>
                <button 
                  type="button"
                  aria-label="Delete chat session"
                  onClick={(e) => handleDeleteSession(s.id, e)}
                  className="opacity-0 group-hover:opacity-100 p-1.5 text-slate-400 hover:text-red-500 hover:bg-red-50 rounded-lg transition-all"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
            {sessions.length === 0 && (
              <div className="text-sm text-slate-400 text-center py-6 px-4">
                No recent chats found. Start a new conversation!
              </div>
            )}
          </div>
        </ScrollArea>
      </div>

      {/* Main Chat Area */}
      <div className="flex-1 flex flex-col min-w-0 min-h-0 bg-slate-50/30">
        
        {/* Header */}
        <div className="h-[76px] flex items-center justify-between px-4 sm:px-6 border-b border-slate-200 bg-white shrink-0">
          <div className="flex items-center gap-3 sm:gap-4 min-w-0">
            <div className="relative shrink-0">
              <div className="absolute inset-0 bg-cyan-400 blur-md opacity-25 rounded-full"></div>
              <div className="relative w-10 h-10 sm:w-11 sm:h-11 rounded-2xl bg-white flex items-center justify-center border border-slate-200 shadow-sm overflow-hidden">
                <img src="/logo.png" alt="FutureForge AI Mentor Logo" className="w-full h-full object-cover" />
              </div>
              <div className="absolute -bottom-0.5 -right-0.5 w-3 h-3 bg-emerald-400 border-2 border-white rounded-full"></div>
            </div>
            <div className="min-w-0">
              <h2 className="font-extrabold text-slate-900 tracking-tight text-base sm:text-lg truncate">FutureForge AI Mentor</h2>
              <p className="text-[11px] sm:text-xs font-semibold uppercase tracking-wider text-cyan-600 flex items-center gap-1.5 mt-0.5 truncate">
                <Activity className="w-3 h-3 shrink-0" /> Staff Engineer Brain Active
              </p>
            </div>
          </div>

          {/* Header Action Buttons (shown on mobile/tablet where sidebar is hidden) */}
          <div className="flex items-center gap-2 md:hidden shrink-0">
            <Button
              onClick={handleNewChat}
              variant="outline"
              size="sm"
              className="hidden sm:flex border-cyan-200 text-cyan-700 hover:bg-cyan-50 font-semibold gap-1.5 h-9"
            >
              <Plus className="w-4 h-4" /> New Chat
            </Button>

            {/* Mobile History Sheet */}
            <div>
              <Sheet open={mobileHistoryOpen} onOpenChange={setMobileHistoryOpen}>
                <SheetTrigger asChild>
                  <Button variant="outline" size="sm" className="border-slate-200 text-slate-700 h-9 px-2.5 gap-1.5">
                    <History className="w-4 h-4 text-cyan-600" />
                    <span className="text-xs">Chats</span>
                  </Button>
                </SheetTrigger>
                <SheetContent side="left" className="w-[300px] p-4 bg-white border-slate-200 flex flex-col">
                  <SheetHeader className="border-b border-slate-100 pb-3 mb-3">
                    <SheetTitle className="text-base font-bold flex items-center gap-2">
                      <Sparkles className="w-4 h-4 text-cyan-600" />
                      Session History
                    </SheetTitle>
                  </SheetHeader>
                  <Button 
                    onClick={() => {
                      handleNewChat();
                      setMobileHistoryOpen(false);
                    }}
                    className="w-full mb-3"
                  >
                    <Plus className="w-4 h-4" /> New Chat
                  </Button>
                  <ScrollArea className="flex-1 pr-1">
                    <div className="space-y-1.5">
                      {sessions.map(s => (
                        <div 
                          key={s.id} 
                          onClick={() => {
                            handleSelectSession(s.id);
                            setMobileHistoryOpen(false);
                          }}
                          className={`flex items-center justify-between p-2.5 cursor-pointer rounded-lg text-sm transition-all ${
                            activeSessionId === s.id 
                              ? 'bg-cyan-50 text-cyan-800 font-semibold border border-cyan-200' 
                              : 'hover:bg-slate-50 text-slate-600'
                          }`}
                        >
                          <div className="flex items-center gap-2 truncate pr-2">
                            <MessageSquare className="w-3.5 h-3.5 shrink-0 text-cyan-600" />
                            <span className="truncate">{s.title}</span>
                          </div>
                          <button
                            onClick={(e) => handleDeleteSession(s.id, e)}
                            className="p-1 text-slate-400 hover:text-red-500 rounded"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))}
                      {sessions.length === 0 && (
                        <p className="text-xs text-slate-400 text-center py-6">No chat sessions yet</p>
                      )}
                    </div>
                  </ScrollArea>
                </SheetContent>
              </Sheet>
            </div>
          </div>
        </div>

        {/* Messages */}
        <div className="flex-1 min-h-0 px-4 sm:px-6 py-6 overflow-y-auto custom-scrollbar" ref={scrollRef}>
          {messages.length === 0 && !isLoading ? (
            <motion.div initial={{ opacity: 0, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} className="h-full flex flex-col items-center justify-center text-center space-y-6 py-6">
              <div className="relative">
                <div className="absolute inset-0 bg-cyan-200/70 blur-xl rounded-full"></div>
                <div className="w-20 h-20 bg-white border border-slate-200 rounded-2xl flex items-center justify-center relative z-10 shadow-lg">
                  <Sparkles className="w-9 h-9 text-cyan-500" />
                </div>
              </div>
              <div className="space-y-2">
                <h3 className="text-2xl font-bold text-slate-900 tracking-tight">System Initialized</h3>
                <p className="max-w-md text-sm text-slate-600 leading-relaxed mx-auto">
                  I am FutureForge AI Mentor, your technical career strategist. Ask me to review your skills, suggest roadmap adjustments, or prep you for technical interviews.
                </p>
              </div>
              <div className="flex flex-wrap items-center justify-center gap-2 max-w-2xl pt-2">
                {[
                  'How do I prepare for the Initial 30-Mark Assessment?',
                  'Explain the 95% mastery roadmap policy',
                  'Teach me active recall & system design basics',
                ].map((prompt) => (
                  <button
                    key={prompt}
                    type="button"
                    onClick={() => setInput(prompt)}
                    className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-medium text-slate-700 hover:border-cyan-300 hover:bg-cyan-50 hover:text-cyan-800 transition-colors shadow-xs"
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            </motion.div>
          ) : (
            <div className="w-full max-w-4xl mx-auto space-y-8 pb-4">
              <AnimatePresence>
                {messages.map((msg) => {
                  const isUser = msg.role === 'USER';
                  return (
                    <motion.div 
                      key={msg.id}
                      initial={{ opacity: 0, y: 20 }}
                      animate={{ opacity: 1, y: 0 }}
                      className={`flex gap-4 ${isUser ? 'flex-row-reverse' : ''}`}
                    >
                      <div className="mt-auto mb-1 flex-shrink-0">
                        {isUser ? (
                          <div className="w-8 h-8 rounded-full bg-slate-100 border border-slate-200 flex items-center justify-center shadow-md">
                            <User className="w-4 h-4 text-slate-500" />
                          </div>
                        ) : (
                          <div className="w-8 h-8 rounded-xl bg-white border border-slate-100 flex items-center justify-center shadow-xs overflow-hidden">
                            <img src="/logo.png" alt="FutureForge AI Mentor Logo" className="w-full h-full object-cover" />
                          </div>
                        )}
                      </div>
                      
                      <div className={`flex flex-col ${isUser ? 'items-end' : 'items-start'} max-w-[85%] min-w-0`}>
                        <div 
                          className={`max-w-full px-6 py-4 text-[15px] leading-relaxed shadow-sm border backdrop-blur-md overflow-hidden break-words ${
                            isUser 
                              ? 'bg-cyan-600/90 text-white rounded-[1.5rem] rounded-br-sm border-cyan-500/50' 
                              : 'bg-white/80 text-slate-800 rounded-[1.5rem] rounded-bl-sm border-slate-200'
                          }`}
                        >
                          {isUser ? (
                            msg.content
                          ) : (
                            <div className="prose prose-sm max-w-none text-slate-800 prose-p:text-slate-800 prose-p:leading-relaxed prose-pre:bg-slate-50 prose-pre:border prose-pre:border-slate-200 prose-pre:shadow-inner prose-pre:overflow-x-auto prose-code:text-cyan-700 prose-strong:text-cyan-700 prose-strong:font-bold prose-a:text-teal-600">
                              <ReactMarkdown>{msg.content}</ReactMarkdown>
                            </div>
                          )}
                        </div>
                        <span className="text-[10px] font-medium uppercase tracking-wider text-slate-500 mt-2 px-2">
                          {new Date(msg.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                        </span>
                      </div>
                    </motion.div>
                  )
                })}
              </AnimatePresence>

              {isLoading && (
                <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} className="flex gap-4 items-end">
                  <div className="w-8 h-8 rounded-xl bg-white border border-slate-100 flex items-center justify-center shadow-xs mb-1 flex-shrink-0 overflow-hidden">
                    <img src="/logo.png" alt="FutureForge AI Mentor Logo" className="w-full h-full object-cover" />
                  </div>
                  <div className="bg-white/80 backdrop-blur-md border border-slate-200 px-6 py-5 rounded-[1.5rem] rounded-bl-sm flex items-center gap-2 shadow-sm">
                    <div className="w-2 h-2 bg-cyan-400 rounded-full animate-bounce [animation-delay:-0.3s]"></div>
                    <div className="w-2 h-2 bg-cyan-400 rounded-full animate-bounce [animation-delay:-0.15s]"></div>
                    <div className="w-2 h-2 bg-cyan-400 rounded-full animate-bounce"></div>
                  </div>
                </motion.div>
              )}
              <div ref={bottomRef} />
            </div>
          )}
        </div>

        {/* Input Area */}
        <div className="p-4 sm:p-5 bg-white border-t border-slate-200 shrink-0">
          <form onSubmit={handleSend} className="relative flex items-center max-w-4xl mx-auto">
            <Input 
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask FutureForge AI Mentor..."
              className="h-14 pr-14 pl-5 rounded-2xl bg-slate-50 border border-slate-200 text-slate-900 placeholder:text-slate-400 focus-visible:ring-cyan-500 focus-visible:border-cyan-500/50 text-base shadow-inner transition-all"
              disabled={isLoading}
            />
            <Button 
              type="submit" 
              size="icon" 
              aria-label="Send message"
              disabled={!input.trim() || isLoading}
              className="absolute right-2 size-10"
            >
              <Send className="w-4 h-4 ml-0.5" />
            </Button>
          </form>
        </div>

      </div>
    </div>
  )
}

export default Chat
