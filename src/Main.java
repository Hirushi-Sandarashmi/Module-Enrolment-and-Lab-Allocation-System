import mes.auth.*;
import mes.configuration.StrategyFactory;
import mes.domain.*;
import mes.infrastructure.queue.RequestQueue;
import mes.model.*;
import mes.readerswriters.StateAccess;
import mes.service.ConcurrentEnrolmentRecords;
import mes.worker.EnrolmentConsumer;
import mes.worker.LecturerRequestSubmitter;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Fixed-size Swing MES with role-based tabs, searchable tables and accessible dialogs. */
public class Main {
    private static final Color YELLOW=new Color(255,205,0), BLACK=new Color(25,25,25), WHITE=Color.WHITE, PALE=new Color(255,248,215);
    private static final int QUEUE_CAPACITY=100, MODULE_CAPACITY=30, LAB_CAPACITY=10, WAITLIST_LIMIT=20;
    private static final List<String> MODULES=new ArrayList<>(List.of("7MMCS006C.1","7BUIS008C.1","7BUIS027C.2","7BDIN004C.3","7SENG007C.1"));
    private static final AtomicLong IDS=new AtomicLong(1);
    private final JFrame frame=new JFrame("Module Enrolment System");
    private final RequestQueue<EnrolmentRequest> queue;
    private final ConcurrentEnrolmentRecords records;
    private final AuthenticationService auth=new AuthenticationService();
    private UserAccount user;
    private JPanel activeCards;
    private JPanel enrollmentPage;
    private String currentCardKey="Home";
    private String previousModuleCardKey="Modules";
    private String previousEnrolmentCard="Modules";
    private JTable myStatusTable;
    private JTable withdrawTable;
    private String myStatusStudentId;
    private String pcName,rwName;
    private String selectedLeaderModule;
    private String selectedRegistrarModule;
    private Main(String pc,String rw){pcName=pc;rwName=rw;queue=StrategyFactory.queue(pc,QUEUE_CAPACITY);StateAccess a=StrategyFactory.records(rw,true);records=new ConcurrentEnrolmentRecords(a);
        add("7MMCS006C.1",2026,"Usability and User Experience Design");add("7BUIS008C.1",2026,"Data Mining and Machine Learning");add("7BUIS027C.2",2026,"Cloud Computing Applications");add("7BDIN004C.3",2026,"Advanced Big Data Analytics");add("7SENG007C.1",2026,"Concurrent and Distributed Systems");
        new Thread(new EnrolmentConsumer(queue,records,s->SwingUtilities.invokeLater(()->requestCompleted(s))),"request-consumer").start();
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);frame.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosing(java.awt.event.WindowEvent e){queue.close();frame.dispose();}});
        login();
    }
    private void add(String c,int y,String title){records.createModule(c,y,title,MODULE_CAPACITY,WAITLIST_LIMIT);for(int i=1;i<=3;i++)records.createLabGroup(c,"Lab-"+i,"Slot-"+i,LAB_CAPACITY);records.setOpen(c,true);}
    private void login(){
        JPanel p=new JPanel(new GridBagLayout()); p.setBackground(WHITE); p.setBorder(new EmptyBorder(28,40,28,40));
        GridBagConstraints g=new GridBagConstraints(); g.insets=new Insets(9,8,9,8); g.fill=GridBagConstraints.HORIZONTAL; g.gridx=0; g.gridy=0; g.gridwidth=2;
        JLabel title=new JLabel("MODULE ENROLMENT SYSTEM",SwingConstants.CENTER); title.setFont(new Font("SansSerif",Font.BOLD,23)); title.setForeground(BLACK); p.add(title,g);
        g.gridy++; JLabel cfg=new JLabel("Configuration: "+pcName+" + "+rwName,SwingConstants.CENTER); p.add(cfg,g);
        g.gridwidth=1; g.gridy++; p.add(new JLabel("Username"),g); JTextField name=new JTextField("20251202",22); g.gridx=1; p.add(name,g);
        g.gridx=0; g.gridy++; p.add(new JLabel("Password"),g); JPasswordField pass=new JPasswordField("Student@iit",22); g.gridx=1; p.add(pass,g);
        g.gridx=0; g.gridy++; g.gridwidth=2; JButton b=button("🔐  Login"); p.add(b,g);
        b.addActionListener(e->{
            String enteredName=name.getText().trim(); String enteredPassword=new String(pass.getPassword());
            if(enteredName.isEmpty()&&enteredPassword.isEmpty()){error("Missing login details","Please enter your username and password.");return;}
            if(enteredName.isEmpty()){error("Missing username","Please enter your username.");return;}
            if(enteredPassword.isEmpty()){error("Missing password","Please enter your password.");return;}
            Optional<UserAccount> found=auth.login(enteredName,enteredPassword);
            if(found.isEmpty()){error("Login failed","Username or password is incorrect.");return;}
            user=found.get(); dashboard();
        });
        show(p,520,340);
    }    private String titleFor(Role r){return switch(r){case STUDENT->"Student Dashboard";case MODULE_LEADER->"Module Leader Dashboard";case REGISTRAR->"Registrar Dashboard";};}
    private void dashboard(){
        JPanel root=new JPanel(new BorderLayout());root.setBackground(WHITE);
        JPanel top=new JPanel(new BorderLayout());top.setBackground(YELLOW);top.setBorder(new EmptyBorder(11,18,11,16));
        JLabel title=new JLabel("MODULE ENROLMENT SYSTEM");title.setForeground(BLACK);title.setFont(new Font("SansSerif",Font.BOLD,17));top.add(title,BorderLayout.WEST);
        JPanel account=new JPanel(new FlowLayout(FlowLayout.RIGHT,12,0));account.setOpaque(false);JLabel who=new JLabel("●  "+user.username()+"  |  "+titleFor(user.role()));who.setForeground(BLACK);who.setFont(new Font("SansSerif",Font.BOLD,13));JButton logout=button("Logout");account.add(who);account.add(logout);top.add(account,BorderLayout.EAST);logout.addActionListener(e->{user=null;login();});root.add(top,BorderLayout.NORTH);
        JPanel side=new JPanel();side.setBackground(BLACK);side.setPreferredSize(new Dimension(190,600));side.setLayout(new BoxLayout(side,BoxLayout.Y_AXIS));side.setBorder(new EmptyBorder(18,10,15,10));JLabel brand=new JLabel("  MES");brand.setForeground(YELLOW);brand.setFont(new Font("SansSerif",Font.BOLD,23));brand.setAlignmentX(Component.LEFT_ALIGNMENT);side.add(brand);side.add(Box.createVerticalStrut(20));
        CardLayout cards=new CardLayout();JPanel body=new JPanel(cards);activeCards=body;body.setBackground(WHITE);JPanel home=homePanel();body.add(home,"Home");
        addScreen(side,body,"⌂  Dashboard",home,"Home");addScreen(side,body,"▤  Modules",modulesTab(),"Modules");addScreen(side,body,"⌕  Availability",availabilityTab(),"Availability");
        if(user.role()==Role.STUDENT){addScreen(side,body,"✓  Enrol",enrolTab(),"Enrol");addScreen(side,body,"↩  Withdraw",withdrawTab(),"Withdraw");addScreen(side,body,"◉  My status",statusTab(),"Status");}
        if(user.role()==Role.MODULE_LEADER){addScreen(side,body,"▣  My module",leaderTab(),"Leader");addScreen(side,body,"＋  Capacity",capacityTab(),"Capacity");}
        if(user.role()==Role.REGISTRAR){addScreen(side,body,"▤  Records",recordsTab(),"Records");addScreen(side,body,"＋  Create module",createModuleTab(),"CreateModule");addScreen(side,body,"▧  Lab groups",createLabTab(),"CreateLab");addScreen(side,body,"⚙  Enrolment",openCloseTab(),"Controls");}
        root.add(side,BorderLayout.WEST);root.add(body,BorderLayout.CENTER);frame.setContentPane(root);frame.setSize(1100,760);frame.setResizable(false);frame.setLocationRelativeTo(null);frame.setVisible(true);
    }
    private JPanel homePanel(){
        JPanel page=new JPanel(new BorderLayout(0,14));page.setBackground(WHITE);page.setBorder(new EmptyBorder(20,22,20,22));
        JPanel greeting=new JPanel(new GridLayout(0,1,3,3));greeting.setBackground(WHITE);JLabel hi=label("Welcome back, "+user.username()+"!");hi.setFont(new Font("SansSerif",Font.BOLD,27));greeting.add(hi);greeting.add(label("Manage your modules, laboratory groups and enrolment requests."));page.add(greeting,BorderLayout.NORTH);
        int enrolled=user.role()==Role.STUDENT?records.enrolledModulesForStudent(user.accountId()).size():records.snapshot().enrolledByModule().values().stream().mapToInt(Set::size).sum();int waiting=0;if(user.role()==Role.STUDENT)for(List<String> q:records.snapshot().waitlistByModule().values())if(q.contains(user.accountId()))waiting++;
        JPanel metrics=new JPanel(new GridLayout(1,4,12,12));metrics.setBackground(WHITE);metrics.add(dashboardMetric("AVAILABLE MODULES",Integer.toString(records.browseModules().size()),"▤"));metrics.add(dashboardMetric(user.role()==Role.STUDENT?"MY ENROLMENTS":"TOTAL ENROLMENTS",Integer.toString(enrolled),"✓"));metrics.add(dashboardMetric("MY WAITLISTS",Integer.toString(waiting),"◷"));metrics.add(dashboardMetric("PENDING REQUESTS","0","…"));
        JPanel center=new JPanel(new BorderLayout(12,12));center.setBackground(WHITE);center.add(metrics,BorderLayout.NORTH);
        JPanel middle=new JPanel(new GridLayout(1,2,12,12));middle.setBackground(WHITE);
        JPanel current=cardForm(user.role()==Role.STUDENT?"My current enrolments":"Module overview");if(user.role()==Role.STUDENT){var my=records.enrolledModulesForStudent(user.accountId());if(my.isEmpty())current.add(label("You are not enrolled in a module yet."));else for(var x:my.entrySet()){String inf=records.moduleAvailability(x.getKey());JPanel mini=dashboardEnrolCard(x.getKey(),titleFrom(inf),yearFrom(inf),x.getValue());current.add(mini);}}else{for(String m:MODULES){String inf=records.moduleAvailability(m);current.add(label(m+" — "+titleFrom(inf)+" — "+moduleState(m,inf)));}}
        JPanel activity=cardForm(user.role()==Role.STUDENT?"My current status":"System status");if(user.role()==Role.STUDENT){for(String m:MODULES){String st=records.studentStatus(m,user.accountId());if(!st.equals("NOT FOUND"))activity.add(label(m+" — "+titleFrom(records.moduleAvailability(m))+" — "+st));}if(activity.getComponentCount()==1)activity.add(label("No enrolment or waiting-list activity yet."));}else activity.add(label("Selected strategies: "+pcName+" + "+rwName));middle.add(current);middle.add(activity);center.add(middle,BorderLayout.CENTER);
        JPanel quick=cardForm("Quick actions");JPanel buttons=new JPanel(new GridLayout(1,0,10,10));buttons.setBackground(WHITE);JButton browse=button("▤  Browse modules"),enrol=button("✓  Module enrolment"),withdraw=button("↩  Withdraw"),status=button("◉  My status");browse.addActionListener(e->cardsShow(activeCards,"Modules"));enrol.addActionListener(e->cardsShow(activeCards,"Enrol"));withdraw.addActionListener(e->cardsShow(activeCards,"Withdraw"));status.addActionListener(e->cardsShow(activeCards,"Status"));buttons.add(browse);if(user.role()==Role.STUDENT){buttons.add(enrol);buttons.add(withdraw);buttons.add(status);}else if(user.role()==Role.MODULE_LEADER){JButton my=button("▣  My module");my.addActionListener(e->cardsShow(activeCards,"Leader"));buttons.add(my);}else{JButton create=button("＋  Create module");create.addActionListener(e->cardsShow(activeCards,"CreateModule"));buttons.add(create);}quick.add(buttons);center.add(quick,BorderLayout.SOUTH);page.add(center,BorderLayout.CENTER);return page;
    }
    private JPanel dashboardMetric(String caption,String value,String icon){JPanel c=new JPanel(new BorderLayout(10,0));c.setBackground(PALE);c.setBorder(new CompoundBorder(new LineBorder(YELLOW,2,true),new EmptyBorder(12,14,12,14)));JLabel i=label(icon);i.setFont(new Font("SansSerif",Font.BOLD,25));JPanel text=new JPanel(new GridLayout(0,1,2,2));text.setOpaque(false);JLabel v=label(value);v.setFont(new Font("SansSerif",Font.BOLD,24));text.add(v);text.add(label(caption));c.add(i,BorderLayout.WEST);c.add(text,BorderLayout.CENTER);return c;}
    private JPanel dashboardEnrolCard(String code,String title,String year,String lab){JPanel c=new JPanel(new GridLayout(0,1,4,4));c.setBackground(WHITE);c.setBorder(new CompoundBorder(new LineBorder(YELLOW,1,true),new EmptyBorder(9,10,9,10)));JLabel h=label(code+"   ENROLLED");h.setFont(new Font("SansSerif",Font.BOLD,14));h.setForeground(new Color(30,120,45));c.add(h);c.add(label(title));c.add(label(year+"   |   "+lab));JButton view=button("View enrolment");view.addActionListener(e->showEnrolledDetails(code));c.add(view);return c;}    private JPanel statCard(String name,String value){JPanel c=new JPanel(new GridLayout(0,1,4,6));c.setBackground(PALE);c.setBorder(new CompoundBorder(new LineBorder(YELLOW,2,true),new EmptyBorder(14,14,14,14)));JLabel a=label(name);a.setFont(new Font("SansSerif",Font.BOLD,12));JLabel b=label(value);b.setFont(new Font("SansSerif",Font.BOLD,20));c.add(a);c.add(b);return c;}
    private void addScreen(JPanel side,JPanel body,String navLabel,JPanel screen,String key){
        JButton b=new JButton(navLabel);b.setAlignmentX(Component.LEFT_ALIGNMENT);b.setMaximumSize(new Dimension(170,42));b.setHorizontalAlignment(SwingConstants.LEFT);b.setBackground(BLACK);b.setForeground(WHITE);b.setBorder(new EmptyBorder(9,10,9,8));b.setFocusPainted(false);b.addActionListener(e->{if(key.equals("Status")&&myStatusTable!=null)refreshStatusTable(myStatusTable,myStatusStudentId);if(key.equals("Withdraw")&&withdrawTable!=null)refreshWithdrawTable(withdrawTable,user.accountId());cardsShow(body,key);});side.add(b);side.add(Box.createVerticalStrut(5));
        JPanel page=new JPanel(new BorderLayout(0,12));page.setBackground(WHITE);page.setBorder(new EmptyBorder(18,20,20,20));
        String heading=navLabel.replaceAll("^[^A-Za-z0-9]+\\s*","");JLabel title=label(heading);title.setFont(new Font("SansSerif",Font.BOLD,22));title.setBorder(new CompoundBorder(new MatteBorder(0,0,3,0,YELLOW),new EmptyBorder(0,0,10,0)));page.add(title,BorderLayout.NORTH);page.add(screen,BorderLayout.CENTER);body.add(page,key);
    }    private void cardsShow(JPanel body,String key){currentCardKey=key;((CardLayout)body.getLayout()).show(body,key);}
    private void requestCompleted(String message){info("Request processed",message);String target=currentCardKey;dashboard();if(target!=null&&!target.startsWith("ModuleDetails-"))cardsShow(activeCards,target);else cardsShow(activeCards,"Modules");}
    private JPanel modulesTab(){
        JPanel page=new JPanel(new BorderLayout(10,12));page.setBackground(WHITE);page.setBorder(new EmptyBorder(14,14,14,14));
        JPanel searchRow=new JPanel(new BorderLayout(8,0));searchRow.setBackground(WHITE);JTextField search=new JTextField();JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));buttons.setBackground(WHITE);JButton find=button("Search"),clear=button("Clear");buttons.add(find);buttons.add(clear);searchRow.add(label("Search modules"),BorderLayout.WEST);searchRow.add(search,BorderLayout.CENTER);searchRow.add(buttons,BorderLayout.EAST);
        JPanel cards=new JPanel(new GridLayout(0,2,14,14));cards.setBackground(WHITE);JScrollPane scroll=new JScrollPane(cards);scroll.setBorder(BorderFactory.createEmptyBorder());scroll.getVerticalScrollBar().setUnitIncrement(18);
        Runnable render=()->{cards.removeAll();String q=search.getText().trim().toLowerCase();for(String code:MODULES){String info=records.moduleAvailability(code);String title=titleFrom(info);if(!q.isEmpty()&&!code.toLowerCase().contains(q)&&!title.toLowerCase().contains(q))continue;cards.add(moduleCard(code));}cards.revalidate();cards.repaint();};
        find.addActionListener(e->{render.run();if(cards.getComponentCount()==0)warn("No modules match your search.");});clear.addActionListener(e->{search.setText("");render.run();});render.run();page.add(searchRow,BorderLayout.NORTH);page.add(scroll,BorderLayout.CENTER);return page;
    }
    private JPanel availabilityTab(){
        JPanel page=new JPanel(new BorderLayout(10,12));page.setBackground(WHITE);page.setBorder(new EmptyBorder(14,14,14,14));
        JPanel searchRow=new JPanel(new BorderLayout(8,0));searchRow.setBackground(WHITE);JTextField search=new JTextField();JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));buttons.setBackground(WHITE);JButton find=button("Search"),clear=button("Clear");buttons.add(find);buttons.add(clear);searchRow.add(label("Search module or lab"),BorderLayout.WEST);searchRow.add(search,BorderLayout.CENTER);searchRow.add(buttons,BorderLayout.EAST);
        JPanel cards=new JPanel(new GridLayout(0,2,14,14));cards.setBackground(WHITE);JScrollPane scroll=new JScrollPane(cards);scroll.setBorder(BorderFactory.createEmptyBorder());scroll.getVerticalScrollBar().setUnitIncrement(18);
        Runnable render=()->{cards.removeAll();String q=search.getText().trim().toLowerCase();for(String code:MODULES){String info=records.moduleAvailability(code);if(!q.isEmpty()&&!code.toLowerCase().contains(q)&&!titleFrom(info).toLowerCase().contains(q)&&records.labDetails(code).stream().noneMatch(l->l.groupId().toLowerCase().contains(q)))continue;cards.add(moduleCard(code));}cards.revalidate();cards.repaint();};
        find.addActionListener(e->{render.run();if(cards.getComponentCount()==0)warn("No modules or labs match your search.");});clear.addActionListener(e->{search.setText("");render.run();});render.run();page.add(searchRow,BorderLayout.NORTH);page.add(scroll,BorderLayout.CENTER);return page;
    }
    private JPanel moduleCard(String code){
        String info=records.moduleAvailability(code);JPanel card=new JPanel(new BorderLayout(8,8));card.setBackground(WHITE);card.setBorder(new CompoundBorder(new LineBorder(new Color(220,220,220),1,true),new EmptyBorder(14,14,14,14)));
        JLabel codeLabel=label(code);codeLabel.setFont(new Font("SansSerif",Font.BOLD,17));String moduleState=moduleState(code,info);JLabel open=new JLabel(moduleState);open.setOpaque(true);open.setBackground(moduleState.equals("Open")?new Color(210,242,215):new Color(255,224,224));open.setForeground(moduleState.equals("Open")?new Color(25,115,50):new Color(175,40,40));open.setBorder(new EmptyBorder(4,8,4,8));JPanel badges=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));badges.setOpaque(false);badges.add(open);
        if(user.role()==Role.STUDENT){String st=records.studentStatus(code,user.accountId());String txt=st.startsWith("ENROLLED")?"Enrolled":st.startsWith("WAITLIST")?st:"Not enrolled";JLabel badge=new JLabel(txt);badge.setOpaque(true);badge.setBackground(st.startsWith("ENROLLED")?new Color(125,205,120):st.startsWith("WAITLIST")?new Color(255,225,90):new Color(238,238,238));badge.setBorder(new EmptyBorder(4,8,4,8));badges.add(badge);}
        JPanel top=new JPanel(new BorderLayout());top.setOpaque(false);top.add(codeLabel,BorderLayout.WEST);top.add(badges,BorderLayout.EAST);card.add(top,BorderLayout.NORTH);
        JPanel details=new JPanel(new GridLayout(0,1,4,4));details.setOpaque(false);details.add(label(titleFrom(info)));details.add(label("Academic year: "+yearFrom(info)));details.add(label("Module seats used / total: "+seatText(info)));details.add(label("Waiting-list limit: "+records.waitlistLimit(code)));details.add(label("Laboratory groups:"));for(var lab:records.labDetails(code))details.add(label("  "+lab.groupId()+" | "+lab.timeSlot()+" | "+lab.occupied()+" / "+lab.capacity()+" occupied | "+lab.available()+" available"));card.add(details,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setBackground(WHITE);JButton view=button("View details");view.addActionListener(e->showModuleDetails(code));actions.add(view);if(user.role()==Role.STUDENT){boolean enrolled=records.enrolledModulesForStudent(user.accountId()).containsKey(code);JButton action=button(enrolled?"View":"Enrol");action.addActionListener(e->{if(enrolled)showEnrolledDetails(code);else openEnrollmentForModule(code);});actions.add(action);}card.add(actions,BorderLayout.SOUTH);return card;
    }    private void showEnrolledDetails(String code){
        String student=user.accountId();String lab=records.enrolledModulesForStudent(student).get(code);if(lab==null){info("Not enrolled","This account is not currently enrolled in that module.");return;}
        String info=records.moduleAvailability(code);JPanel p=new JPanel(new BorderLayout(12,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(18,20,20,20));JLabel h=label("My enrolment — "+code);h.setFont(new Font("SansSerif",Font.BOLD,22));h.setBorder(new CompoundBorder(new MatteBorder(0,0,3,0,YELLOW),new EmptyBorder(0,0,10,0)));p.add(h,BorderLayout.NORTH);
        JPanel card=cardForm("Enrolled details");card.add(label("Student ID: "+student));card.add(label("Module: "+titleFrom(info)));card.add(label("Academic year: "+yearFrom(info)));card.add(label("Status: ENROLLED"));card.add(label("Laboratory group: "+lab));var details=records.labDetails(code).stream().filter(x->x.groupId().equals(lab)).findFirst().orElse(null);if(details!=null)card.add(label("Time slot: "+details.timeSlot()));p.add(card,BorderLayout.CENTER);JPanel bottom=new JPanel(new FlowLayout(FlowLayout.RIGHT));bottom.setBackground(WHITE);JButton back=button("Back to "+(previousEnrolmentCard.equals("Enrol")?"enrolment list":"module list"));back.addActionListener(e->cardsShow(activeCards,previousEnrolmentCard));bottom.add(back);p.add(bottom,BorderLayout.SOUTH);String key="MyEnrolment-"+code;activeCards.add(p,key);cardsShow(activeCards,key);
    }    private void showModuleDetails(String code){
        previousModuleCardKey=Set.of("Modules","Availability","Records").contains(currentCardKey)?currentCardKey:"Modules";String key="ModuleDetails-"+code;JPanel p=new JPanel(new BorderLayout(12,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(18,20,20,20));String info=records.moduleAvailability(code);JLabel h=label(code+" — "+titleFrom(info));h.setFont(new Font("SansSerif",Font.BOLD,22));h.setBorder(new CompoundBorder(new MatteBorder(0,0,3,0,YELLOW),new EmptyBorder(0,0,10,0)));p.add(h,BorderLayout.NORTH);
        JPanel body=new JPanel(new BorderLayout(10,10));body.setBackground(WHITE);JPanel summary=cardForm("Module details");summary.add(label("Academic year: "+yearFrom(info)));summary.add(label("Seats used / capacity: "+seatText(info)));summary.add(label("Enrolment: "+openText(info)));summary.add(label("Waiting-list limit: "+records.waitlistLimit(code)));body.add(summary,BorderLayout.NORTH);
        JTable labs=table(new String[]{"Lab group","Time slot","Capacity","Occupied","Available"});for(var lab:records.labDetails(code))tableModel(labs).addRow(new Object[]{lab.groupId(),lab.timeSlot(),lab.capacity(),lab.occupied(),lab.available()});body.add(scroll(labs),BorderLayout.CENTER);p.add(body,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setBackground(WHITE);JButton back=button("Back to "+previousModuleCardKey.toLowerCase(Locale.ROOT));back.addActionListener(e->cardsShow(activeCards,previousModuleCardKey));actions.add(back);if(user.role()==Role.STUDENT){JButton enrol=button("Enrol in this module");enrol.addActionListener(e->openEnrollmentForModule(code));actions.add(enrol);}p.add(actions,BorderLayout.SOUTH);activeCards.add(p,key);cardsShow(activeCards,key);
    }
    private void enrolForModule(String code){if(user.role()!=Role.STUDENT){warn("Only student accounts can enrol.");return;}JComboBox<String> lab=new JComboBox<>(new String[]{"Lab-1","Lab-2","Lab-3"});JTextField id=new JTextField(user.accountId(),12);id.setEditable(false);JPanel form=cardForm("Enrolment request");form.add(fieldRow("Student ID",id));form.add(fieldRow("Choose lab group",lab));int choice=JOptionPane.showConfirmDialog(frame,form,"Enrol in "+code,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);if(choice!=JOptionPane.OK_OPTION)return;try{queue.submit(new EnrolmentRequest(IDS.getAndIncrement(),RequestType.ENROL,user.accountId(),code,(String)lab.getSelectedItem()));info("Enrolment submitted","Your request is queued. The processing result will appear in a message.");}catch(InterruptedException ex){Thread.currentThread().interrupt();error("Interrupted","Request was not submitted.");}}    private JPanel enrolTab(){
        JPanel page=new JPanel(new BorderLayout(12,12));page.setBackground(WHITE);page.setBorder(new EmptyBorder(14,14,14,14));enrollmentPage=page;showEnrollmentSelection();return page;
    }    private void showEnrollmentSelection(){
        if(enrollmentPage==null)return;enrollmentPage.removeAll();JPanel selection=cardForm("Select a module");JLabel hint=label("Step 1 of 3 — Click Enrol on a module row to continue.");hint.setFont(new Font("SansSerif",Font.BOLD,15));
        JTable modules=table(new String[]{"Year","Module code","Module title","Seats","Enrolment","Action"});for(String code:MODULES){String x=records.moduleAvailability(code);boolean enrolled=records.enrolledModulesForStudent(user.accountId()).containsKey(code);tableModel(modules).addRow(new Object[]{yearFrom(x),code,titleFrom(x),seatText(x),moduleState(code,x),enrolled?"View":"Enrol"});}
        modules.setRowSelectionAllowed(false);modules.getColumnModel().getColumn(4).setCellRenderer((table,value,selected,focus,row,col)->statusBadge(String.valueOf(value)));modules.getColumnModel().getColumn(5).setCellRenderer((table,value,isSelected,hasFocus,row,col)->{JButton b=button(String.valueOf(value));b.setOpaque(true);return b;});
        modules.addMouseListener(new java.awt.event.MouseAdapter(){@Override public void mouseClicked(java.awt.event.MouseEvent e){int row=modules.rowAtPoint(e.getPoint()),col=modules.columnAtPoint(e.getPoint());if(row>=0&&col==5){int model=modules.convertRowIndexToModel(row);String code=(String)tableModel(modules).getValueAt(model,1);String action=(String)tableModel(modules).getValueAt(model,5);if(action.equals("View"))showEnrolledDetails(code);else showEnrollmentDetails(code);}}});
        selection.add(hint);selection.add(scroll(modules));enrollmentPage.add(selection,BorderLayout.CENTER);enrollmentPage.revalidate();enrollmentPage.repaint();
    }    private void openEnrollmentForModule(String code){cardsShow(activeCards,"Enrol");showEnrollmentDetails(code);}
    private void showEnrollmentDetails(String code){
        if(enrollmentPage==null)return;enrollmentPage.removeAll();String info=records.moduleAvailability(code);
        JLabel steps=label("✓  1 Select module     →     2 Choose laboratory     →     3 Review and submit");steps.setFont(new Font("SansSerif",Font.BOLD,15));
        JPanel detail=cardForm("Step 2 of 3 — Choose laboratory");detail.add(label(code+" — "+titleFrom(info)));detail.add(label("Academic year: "+yearFrom(info)));detail.add(label("Module seats used / total: "+seatText(info)));detail.add(label("Enrolment: "+openText(info)));
        JTable labs=table(new String[]{"Select","Lab group","Time slot","Capacity","Occupied","Available"});ButtonGroup group=new ButtonGroup();JPanel labChoices=new JPanel(new GridLayout(0,1,4,4));labChoices.setBackground(WHITE);List<JRadioButton> radios=new ArrayList<>();
        for(var lab:records.labDetails(code)){JRadioButton radio=new JRadioButton(lab.groupId()+" — "+lab.timeSlot()+" — "+lab.available()+" places available");radio.setBackground(WHITE);radio.setActionCommand(lab.groupId());group.add(radio);labChoices.add(radio);radios.add(radio);tableModel(labs).addRow(new Object[]{"",lab.groupId(),lab.timeSlot(),lab.capacity(),lab.occupied(),lab.available()});}
        JRadioButton automatic=new JRadioButton("Automatically choose a compatible available lab");automatic.setBackground(WHITE);automatic.setActionCommand("AUTO");group.add(automatic);labChoices.add(automatic);
        JButton review=button("Continue to review");JButton back=button("Back to module list");
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setBackground(WHITE);actions.add(back);actions.add(review);back.addActionListener(e->{showEnrollmentSelection();});
        review.addActionListener(e->{ButtonModel selected=group.getSelection();if(selected==null){warn("Select a laboratory group.");return;}showEnrollmentReview(code,selected.getActionCommand());});
        detail.add(scroll(labs));detail.add(labChoices);JPanel content=new JPanel(new BorderLayout(12,12));content.setBackground(WHITE);content.add(steps,BorderLayout.NORTH);content.add(detail,BorderLayout.CENTER);content.add(actions,BorderLayout.SOUTH);enrollmentPage.add(content,BorderLayout.CENTER);enrollmentPage.revalidate();enrollmentPage.repaint();
    }
    private void showEnrollmentReview(String code,String lab){
        enrollmentPage.removeAll();JPanel card=cardForm("Step 3 of 3 — Review and submit");String info=records.moduleAvailability(code);card.add(label("Student ID: "+user.accountId()));card.add(label("Module: "+code));card.add(label("Title: "+titleFrom(info)));card.add(label("Laboratory choice: "+(lab.equals("AUTO")?"Automatic compatible lab assignment":lab)));card.add(label("Module seats: "+seatText(info)));JLabel result=label("Check these details before submitting.");card.add(result);
        JPanel steps=new JPanel(new BorderLayout());steps.setBackground(WHITE);steps.add(label("✓  1 Select module     ✓  2 Choose laboratory     →     3 Review and submit"),BorderLayout.CENTER);
        JButton back=button("Back to laboratory selection"),submit=button("Confirm enrolment");JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setBackground(WHITE);actions.add(back);actions.add(submit);back.addActionListener(e->showEnrollmentDetails(code));submit.addActionListener(e->{int answer=JOptionPane.showConfirmDialog(frame,"Submit enrolment for "+code+" using "+lab+"?","Confirm enrolment",JOptionPane.YES_NO_OPTION);if(answer!=JOptionPane.YES_OPTION)return;try{queue.submit(new EnrolmentRequest(IDS.getAndIncrement(),RequestType.ENROL,user.accountId(),code,lab));result.setText("Request queued. Processing outcome will be shown in a message.");}catch(InterruptedException ex){Thread.currentThread().interrupt();error("Interrupted","Request was not submitted.");}});
        JPanel content=new JPanel(new BorderLayout(12,12));content.setBackground(WHITE);content.add(steps,BorderLayout.NORTH);content.add(card,BorderLayout.CENTER);content.add(actions,BorderLayout.SOUTH);enrollmentPage.add(content,BorderLayout.CENTER);enrollmentPage.revalidate();enrollmentPage.repaint();
    }    private JPanel withdrawTab(){
        JPanel p=new JPanel(new BorderLayout(12,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(14,14,14,14));String studentId=user.accountId();JPanel identity=cardForm("Your enrolled modules");identity.add(label("Signed-in student ID: "+studentId));identity.add(label("Only your current enrolments are listed. Click Withdraw on a row to continue."));
        JTable t=table(new String[]{"Module code","Module title","Lab group","Action"});withdrawTable=t;refreshWithdrawTable(t,studentId);
        t.getColumnModel().getColumn(3).setCellRenderer((table,value,selected,focus,row,col)->{JButton b=button("Withdraw");b.setOpaque(true);return b;});
        t.addMouseListener(new java.awt.event.MouseAdapter(){public void mouseClicked(java.awt.event.MouseEvent e){int row=t.rowAtPoint(e.getPoint()),col=t.columnAtPoint(e.getPoint());if(row>=0&&col==3){int mr=t.convertRowIndexToModel(row);confirmWithdraw(studentId,(String)tableModel(t).getValueAt(mr,0),(String)tableModel(t).getValueAt(mr,2));}}});
        p.add(identity,BorderLayout.NORTH);p.add(scroll(t),BorderLayout.CENTER);return p;
    }
    private void refreshWithdrawTable(JTable table,String studentId){tableModel(table).setRowCount(0);records.enrolledModulesForStudent(studentId).forEach((m,l)->tableModel(table).addRow(new Object[]{m,titleFrom(records.moduleAvailability(m)),l,"Withdraw"}));}
    private void confirmWithdraw(String studentId,String module,String lab){int yes=JOptionPane.showConfirmDialog(frame,"Withdraw student "+studentId+" from "+module+" / "+lab+"?","Confirm withdrawal",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE);if(yes==JOptionPane.YES_OPTION)try{queue.submit(new EnrolmentRequest(IDS.getAndIncrement(),RequestType.WITHDRAW,studentId,module,null));info("Withdrawal submitted","Request queued. The table refreshes after processing.");}catch(InterruptedException ex){Thread.currentThread().interrupt();error("Interrupted","Withdrawal was not submitted.");}}    private JPanel statusTab(){JPanel p=new JPanel(new BorderLayout(12,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(14,14,14,14));myStatusStudentId=user.accountId();JPanel identity=cardForm("Your enrolment status");identity.add(label("Signed-in student ID: "+myStatusStudentId));JTable table=table(new String[]{"Module code","Module title","Status","Lab group","Waitlist position"});myStatusTable=table;refreshStatusTable(table,myStatusStudentId);identity.add(label("Status refreshes whenever you open this page."));p.add(identity,BorderLayout.NORTH);p.add(scroll(table),BorderLayout.CENTER);return p;}
    private void refreshStatusTable(JTable t,String studentId){if(t==null||studentId==null)return;tableModel(t).setRowCount(0);for(String m:MODULES){String status=records.studentStatus(m,studentId),lab=records.enrolledModulesForStudent(studentId).getOrDefault(m,"—"),position=status.startsWith("WAITLIST position ")?status.substring("WAITLIST position ".length()):"—";tableModel(t).addRow(new Object[]{m,titleFrom(records.moduleAvailability(m)),status.equals("NOT FOUND")?"Not enrolled":status.startsWith("ENROLLED")?"Enrolled":"Waiting",lab,position});}}    private JPanel leaderTab(){JPanel p=new JPanel(new BorderLayout(10,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(14,14,14,14));JTable t=table(new String[]{"Assigned module","Module title","Year","Seats used / total","Waitlist limit","Enrolled students","Waiting list (FIFO)"});var snapshot=records.snapshot();for(String m:user.assignedModuleCodes()){String info=records.moduleAvailability(m);tModel(t).addRow(new Object[]{m,titleFrom(info),yearFrom(info),seatText(info),records.waitlistLimit(m),displayIds(snapshot.enrolledByModule().get(m)),displayIds(snapshot.waitlistByModule().get(m))});}p.add(label("Modules assigned to this module leader"),BorderLayout.NORTH);p.add(scroll(t),BorderLayout.CENTER);return p;}
    private String displayIds(Collection<String> ids){return ids==null||ids.isEmpty()?"None":String.join(", ",ids);}
    private JPanel capacityTab(){
        JPanel p=cardForm("Request a capacity increase");
        JComboBox<String> module=new JComboBox<>(user.assignedModuleCodes().toArray(String[]::new));
        if(selectedLeaderModule!=null)module.setSelectedItem(selectedLeaderModule);
        JComboBox<String> kind=new JComboBox<>(new String[]{"Module seats","Laboratory group seats"});
        JComboBox<String> lab=new JComboBox<>();
        JLabel current=label("");
        JTextField amount=new JTextField(12);
        ((javax.swing.text.AbstractDocument)amount.getDocument()).setDocumentFilter(new javax.swing.text.DocumentFilter(){
            @Override public void insertString(FilterBypass fb,int offset,String text,javax.swing.text.AttributeSet a)throws javax.swing.text.BadLocationException{if(text!=null&&text.matches("[0-9]*"))super.insertString(fb,offset,text,a);}
            @Override public void replace(FilterBypass fb,int offset,int length,String text,javax.swing.text.AttributeSet a)throws javax.swing.text.BadLocationException{if(text!=null&&text.matches("[0-9]*"))super.replace(fb,offset,length,text,a);}
        });
        Runnable refresh=()->{
            String code=(String)module.getSelectedItem();
            if(code==null)return;
            selectedLeaderModule=code;
            current.setText("Current module capacity: "+seatText(records.moduleAvailability(code)));
            lab.removeAllItems();
            for(var group:records.labDetails(code))lab.addItem(group.groupId());
            boolean labRequest=kind.getSelectedIndex()==1;
            lab.setEnabled(labRequest);
            current.setText(labRequest?"Select a lab group to see its current capacity.":"Current module capacity: "+seatText(records.moduleAvailability(code)));
            if(labRequest&&lab.getSelectedItem()!=null){var group=records.labDetails(code).stream().filter(x->x.groupId().equals(lab.getSelectedItem())).findFirst().orElse(null);if(group!=null)current.setText("Current capacity for "+group.groupId()+": "+group.occupied()+" / "+group.capacity());}
        };
        module.addActionListener(e->refresh.run());
        kind.addActionListener(e->refresh.run());
        lab.addActionListener(e->{if(kind.getSelectedIndex()==1&&lab.getSelectedItem()!=null){String code=(String)module.getSelectedItem();var group=records.labDetails(code).stream().filter(x->x.groupId().equals(lab.getSelectedItem())).findFirst().orElse(null);if(group!=null)current.setText("Current capacity for "+group.groupId()+": "+group.occupied()+" / "+group.capacity());}});
        p.add(fieldRow("Assigned module",module));
        p.add(fieldRow("Increase",kind));
        p.add(fieldRow("Laboratory group",lab));
        p.add(current);
        p.add(fieldRow("Additional seats",amount));
        JButton submit=button("Submit capacity request");p.add(submit);refresh.run();
        submit.addActionListener(e->{
            try{
                int seats=Integer.parseInt(amount.getText().trim());if(seats<1)throw new NumberFormatException();
                String code=(String)module.getSelectedItem();RequestType type;String target=null;
                if(kind.getSelectedIndex()==0)type=RequestType.INCREASE_CAPACITY;
                else{type=RequestType.INCREASE_LAB_CAPACITY;target=(String)lab.getSelectedItem();if(target==null)throw new NumberFormatException();}
                EnrolmentRequest request=new EnrolmentRequest(IDS.getAndIncrement(),type,null,code,target,seats);
                amount.setText("");
                new Thread(new LecturerRequestSubmitter(queue,request,message->SwingUtilities.invokeLater(()->error("Capacity request interrupted",message))),"lecturer-request-producer-"+request.requestId()).start();
                info("Capacity request submitted","Your request to add "+seats+" seats to "+(target==null?code+" module capacity":code+" / "+target)+" has been sent to the producer. The updated capacity will appear after processing.");
            }catch(NumberFormatException ex){error("Invalid capacity","Enter a positive whole number and choose a lab group when increasing lab capacity.");}
        });
        return p;
    }    private JPanel recordsTab(){
        JPanel page=new JPanel(new BorderLayout(12,14));page.setBackground(WHITE);page.setBorder(new EmptyBorder(14,14,14,14));
        var initial=records.snapshot();int open=0,waiting=initial.waitlistByModule().values().stream().mapToInt(List::size).sum(),enrolled=initial.enrolledByModule().values().stream().mapToInt(Set::size).sum();
        for(String code:MODULES)if(records.moduleAvailability(code).endsWith("open=true"))open++;
        JPanel metrics=new JPanel(new GridLayout(1,4,10,10));metrics.setBackground(WHITE);metrics.add(statCard("TOTAL MODULES",Integer.toString(MODULES.size())));metrics.add(statCard("OPEN FOR ENROLMENT",Integer.toString(open)));metrics.add(statCard("ENROLLED STUDENTS",Integer.toString(enrolled)));metrics.add(statCard("WAITLISTED",Integer.toString(waiting)));
        JTextField search=new JTextField();JButton find=button("Search"),clear=button("Clear");JPanel searchActions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));searchActions.setBackground(WHITE);searchActions.add(find);searchActions.add(clear);JPanel searchRow=new JPanel(new BorderLayout(10,0));searchRow.setBackground(WHITE);searchRow.add(label("Search module records"),BorderLayout.WEST);searchRow.add(search,BorderLayout.CENTER);searchRow.add(searchActions,BorderLayout.EAST);
        JTable data=table(new String[]{"Module code","Module title","Year","Status","Seats used / total","Enrolled students","Waitlist (FIFO)","Labs","Action"});data.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);int[] widths={125,190,55,90,115,205,205,55,105};for(int i=0;i<widths.length;i++)data.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        data.getColumnModel().getColumn(3).setCellRenderer((table,value,selected,focus,row,col)->statusBadge(String.valueOf(value)));data.getColumnModel().getColumn(8).setCellRenderer((table,value,selected,focus,row,col)->{JButton b=button("View details");b.setOpaque(true);return b;});
        Runnable render=()->{tableModel(data).setRowCount(0);String query=search.getText().trim().toLowerCase(Locale.ROOT);var snapshot=records.snapshot();for(String code:MODULES){String info=records.moduleAvailability(code),title=titleFrom(info),status=moduleState(code,info);String students=displayIds(snapshot.enrolledByModule().get(code)),queue=displayIds(snapshot.waitlistByModule().get(code));int labCount=records.labDetails(code).size();String searchable=(code+" "+title+" "+yearFrom(info)+" "+status+" "+students+" "+queue).toLowerCase(Locale.ROOT);if(!query.isEmpty()&&!searchable.contains(query))continue;tableModel(data).addRow(new Object[]{code,title,yearFrom(info),status,seatText(info),students,queue,labCount,"View details"});}};
        find.addActionListener(e->{render.run();if(data.getRowCount()==0)warn("No module records match your search.");});search.addActionListener(e->find.doClick());clear.addActionListener(e->{search.setText("");render.run();});
        data.addMouseListener(new java.awt.event.MouseAdapter(){@Override public void mouseClicked(java.awt.event.MouseEvent e){int row=data.rowAtPoint(e.getPoint()),col=data.columnAtPoint(e.getPoint());if(row>=0&&col==8){int model=data.convertRowIndexToModel(row);showModuleDetails(String.valueOf(tableModel(data).getValueAt(model,0)));}}});
        JPanel content=new JPanel(new BorderLayout(0,10));content.setBackground(WHITE);content.add(searchRow,BorderLayout.NORTH);JScrollPane scroll=scroll(data);scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);content.add(scroll,BorderLayout.CENTER);
        page.add(metrics,BorderLayout.NORTH);page.add(content,BorderLayout.CENTER);render.run();return page;
    }
    private JPanel createModuleTab(){
        JPanel page=new JPanel(new BorderLayout());page.setBackground(WHITE);page.setBorder(new EmptyBorder(18,18,18,18));
        JPanel form=cardForm("Module information");
        JLabel subtitle=label("Enter the module details below. Required values are marked with *.");subtitle.setFont(new Font("SansSerif",Font.PLAIN,13));subtitle.setForeground(new Color(90,90,90));subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);form.add(subtitle);form.add(Box.createVerticalStrut(14));
        JTextField year=new JTextField("2026",10),code=new JTextField(20),title=new JTextField(36),seats=new JTextField("30",10),wait=new JTextField("20",10);
        for(JTextField field:List.of(year,code,title,seats,wait)){field.setFont(new Font("SansSerif",Font.PLAIN,14));field.setPreferredSize(new Dimension(300,38));field.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));}
        form.add(fieldRow("Academic year *",year));form.add(Box.createVerticalStrut(8));
        form.add(fieldRow("Module code *",code));form.add(Box.createVerticalStrut(8));
        form.add(fieldRow("Module title *",title));form.add(Box.createVerticalStrut(8));
        form.add(fieldRow("Seat capacity *",seats));form.add(Box.createVerticalStrut(8));
        form.add(fieldRow("Waitlist limit *",wait));form.add(Box.createVerticalStrut(16));
        JLabel note=label("New modules start closed. Create their lab groups, then open enrolment.");note.setFont(new Font("SansSerif",Font.PLAIN,12));note.setForeground(new Color(90,90,90));note.setAlignmentX(Component.LEFT_ALIGNMENT);form.add(note);
        JButton create=button("Create module");create.setPreferredSize(new Dimension(190,42));JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));actions.setBackground(WHITE);actions.setAlignmentX(Component.LEFT_ALIGNMENT);actions.add(create);form.add(Box.createVerticalStrut(12));form.add(actions);
                create.addActionListener(e->{
            String yearText=year.getText().trim();if(!yearText.matches("\\d{4}")){validationError("Academic year needed","Enter a four-digit academic year, for example 2026.",year);return;}int y=Integer.parseInt(yearText);if(y<2000||y>2100){validationError("Academic year out of range","Enter a year between 2000 and 2100.",year);return;}
            String moduleCode=code.getText().trim().toUpperCase(Locale.ROOT);if(moduleCode.isEmpty()){validationError("Module code needed","Enter a module code, for example 7SENG007C.1.",code);return;}if(!moduleCode.matches("[A-Z0-9][A-Z0-9._-]{7,}")){validationError("Module code format is incorrect","Use at least 8 characters. Letters, numbers, dots, hyphens and underscores are allowed; a numbers-only code is also allowed. Do not include spaces or other symbols.",code);return;}if(records.browseModules().contains(moduleCode)){validationError("Module code already exists",moduleCode+" is already in the system. Enter a different unique module code.",code);return;}
            String moduleTitle=title.getText().trim();if(moduleTitle.isEmpty()){validationError("Module title needed","Enter the full module title.",title);return;}
            String capacityText=seats.getText().trim();if(!capacityText.matches("\\d+")){validationError("Seat capacity needed","Enter a whole number greater than zero.",seats);return;}int capacity;try{capacity=Integer.parseInt(capacityText);}catch(NumberFormatException ex){validationError("Seat capacity is too large","Enter a smaller whole number of seats.",seats);return;}if(capacity<1){validationError("Seat capacity must be positive","Enter at least 1 seat.",seats);return;}
            String limitText=wait.getText().trim();if(!limitText.matches("\\d+")){validationError("Waitlist limit needed","Enter a whole number. Use 0 if this module has no waitlist.",wait);return;}int limit;try{limit=Integer.parseInt(limitText);}catch(NumberFormatException ex){validationError("Waitlist limit is too large","Enter a smaller whole number, or 0 for no waitlist.",wait);return;}
            try{records.createModule(moduleCode,y,moduleTitle,capacity,limit);MODULES.add(moduleCode);code.setText("");title.setText("");dashboard();cardsShow(activeCards,"CreateModule");info("Module created",moduleCode+" was created. Add its lab groups, then open enrolment. All pages were refreshed.");}catch(IllegalArgumentException ex){validationError("Module not created",ex.getMessage()==null?"Check the module details and try again.":ex.getMessage(),code);}
        });
        page.add(form,BorderLayout.NORTH);return page;
    }
    private JPanel createLabTab(){
        JPanel page=new JPanel(new BorderLayout(0,14));page.setBackground(WHITE);page.setBorder(new EmptyBorder(16,18,18,18));
        JPanel form=cardForm("Create a laboratory group");
        JLabel subtitle=label("Choose a module, then enter a unique lab ID, time slot and seat capacity.");subtitle.setFont(new Font("SansSerif",Font.PLAIN,13));subtitle.setForeground(new Color(90,90,90));subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);form.add(subtitle);form.add(Box.createVerticalStrut(12));
        JComboBox<String> module=new JComboBox<>(MODULES.toArray(String[]::new));if(selectedRegistrarModule!=null)module.setSelectedItem(selectedRegistrarModule);module.setFont(new Font("SansSerif",Font.PLAIN,14));module.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));
        module.setRenderer((list,value,index,selected,focus)->{JLabel item=new JLabel(value==null?"":value+" — "+records.moduleTitle(value));item.setOpaque(true);item.setBorder(new EmptyBorder(5,8,5,8));item.setBackground(selected?new Color(255,235,150):WHITE);item.setForeground(BLACK);return item;});
        JTextField id=new JTextField("Lab-4",12),slot=new JTextField(20),cap=new JTextField("10",10);
        for(JTextField field:List.of(id,slot,cap)){field.setFont(new Font("SansSerif",Font.PLAIN,14));field.setPreferredSize(new Dimension(300,38));field.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));}
        ((javax.swing.text.AbstractDocument)cap.getDocument()).setDocumentFilter(new javax.swing.text.DocumentFilter(){@Override public void insertString(FilterBypass fb,int offset,String text,javax.swing.text.AttributeSet a)throws javax.swing.text.BadLocationException{if(text!=null&&text.matches("[0-9]*"))super.insertString(fb,offset,text,a);}@Override public void replace(FilterBypass fb,int offset,int length,String text,javax.swing.text.AttributeSet a)throws javax.swing.text.BadLocationException{if(text!=null&&text.matches("[0-9]*"))super.replace(fb,offset,length,text,a);}});
        form.add(fieldRow("Module",module));form.add(Box.createVerticalStrut(7));form.add(fieldRow("Lab ID",id));form.add(Box.createVerticalStrut(7));form.add(fieldRow("Time slot",slot));form.add(Box.createVerticalStrut(7));form.add(fieldRow("Capacity",cap));form.add(Box.createVerticalStrut(12));
        JTable groups=table(new String[]{"Lab ID","Time slot","Capacity","Occupied","Available"});
        JPanel existing=new JPanel(new BorderLayout(0,8));existing.setBackground(WHITE);existing.setBorder(new CompoundBorder(new LineBorder(new Color(220,220,220),1,true),new EmptyBorder(12,14,12,14)));JLabel heading=label("Existing lab groups");heading.setFont(new Font("SansSerif",Font.BOLD,15));existing.add(heading,BorderLayout.NORTH);existing.add(scroll(groups),BorderLayout.CENTER);
        Runnable refresh=()->{tableModel(groups).setRowCount(0);String code=(String)module.getSelectedItem();if(code!=null)for(var lab:records.labDetails(code))tableModel(groups).addRow(new Object[]{lab.groupId(),lab.timeSlot(),lab.capacity(),lab.occupied(),lab.available()});};module.addActionListener(e->{selectedRegistrarModule=(String)module.getSelectedItem();refresh.run();});
        JButton create=button("Create lab group");create.setPreferredSize(new Dimension(190,42));JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));actions.setBackground(WHITE);actions.setAlignmentX(Component.LEFT_ALIGNMENT);actions.add(create);form.add(actions);
        create.addActionListener(e->{try{String code=(String)module.getSelectedItem(),lab=new LabGroupId(id.getText().trim()).value();int capacity=Integer.parseInt(cap.getText().trim());if(capacity<1||slot.getText().isBlank())throw new IllegalArgumentException();records.createLabGroup(code,lab,slot.getText().trim(),capacity);selectedRegistrarModule=code;dashboard();cardsShow(activeCards,"CreateLab");info("Lab group created",lab+" was added to "+code+" — "+records.moduleTitle(code)+". Other pages now show the new group.");}catch(Exception ex){error("Lab group not created","Check the selected module, unique lab ID, time slot and positive capacity.");}});
        refresh.run();page.add(form,BorderLayout.NORTH);page.add(existing,BorderLayout.CENTER);return page;
    }
    private JPanel openCloseTab(){
        JPanel page=new JPanel(new BorderLayout());page.setBackground(WHITE);page.setBorder(new EmptyBorder(18,18,18,18));
        JPanel controls=cardForm("Enrolment controls");
        JLabel description=label("Choose a module to control whether students can submit enrolment requests.");description.setFont(new Font("SansSerif",Font.PLAIN,13));description.setForeground(new Color(90,90,90));description.setAlignmentX(Component.LEFT_ALIGNMENT);controls.add(description);controls.add(Box.createVerticalStrut(16));
        JComboBox<String> module=new JComboBox<>(MODULES.toArray(String[]::new));if(selectedRegistrarModule!=null)module.setSelectedItem(selectedRegistrarModule);module.setFont(new Font("SansSerif",Font.PLAIN,14));module.setMaximumSize(new Dimension(Integer.MAX_VALUE,40));
        JLabel details=label("");details.setFont(new Font("SansSerif",Font.BOLD,14));details.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel state=label("");state.setFont(new Font("SansSerif",Font.BOLD,14));state.setBorder(new CompoundBorder(new LineBorder(new Color(220,220,220),1,true),new EmptyBorder(10,12,10,12)));state.setAlignmentX(Component.LEFT_ALIGNMENT);
        controls.add(fieldRow("Module",module));controls.add(Box.createVerticalStrut(10));controls.add(details);controls.add(Box.createVerticalStrut(10));controls.add(state);controls.add(Box.createVerticalStrut(16));
        JButton open=button("Open enrolment"),close=button("Close enrolment");open.setPreferredSize(new Dimension(190,44));close.setPreferredSize(new Dimension(190,44));
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,10,0));actions.setBackground(WHITE);actions.setAlignmentX(Component.LEFT_ALIGNMENT);actions.add(open);actions.add(close);controls.add(actions);
        Runnable refresh=()->{String code=(String)module.getSelectedItem();if(code==null)return;selectedRegistrarModule=code;String info=records.moduleAvailability(code);details.setText(code+" — "+titleFrom(info)+"  |  Academic year "+yearFrom(info));boolean isOpen=info.endsWith("open=true");state.setText("Enrolment status: "+(isOpen?"OPEN":"CLOSED"));state.setBackground(isOpen?new Color(220,245,225):new Color(255,225,225));state.setForeground(isOpen?new Color(20,115,50):new Color(180,35,35));state.setOpaque(true);open.setEnabled(!isOpen);close.setEnabled(isOpen);};
        module.addActionListener(e->refresh.run());
        open.addActionListener(e->{String code=(String)module.getSelectedItem();int answer=JOptionPane.showConfirmDialog(frame,"Open enrolment for "+code+"? Students will be able to submit enrolment requests.","Confirm opening enrolment",JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE);if(answer!=JOptionPane.YES_OPTION)return;records.setOpen(code,true);selectedRegistrarModule=code;dashboard();cardsShow(activeCards,"Controls");info("Enrolment opened",code+" is now open. Module, availability and student pages have been refreshed.");});
        close.addActionListener(e->{String code=(String)module.getSelectedItem();int answer=JOptionPane.showConfirmDialog(frame,"Close enrolment for "+code+"? Students will no longer be able to submit new enrolment requests.","Confirm closing enrolment",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE);if(answer!=JOptionPane.YES_OPTION)return;records.setOpen(code,false);selectedRegistrarModule=code;dashboard();cardsShow(activeCards,"Controls");info("Enrolment closed",code+" is now closed. Module, availability and student pages have been refreshed.");});
        refresh.run();page.add(controls,BorderLayout.NORTH);return page;
    }
    private void validationError(String title,String message,JComponent field){JOptionPane.showMessageDialog(frame,message,title,JOptionPane.WARNING_MESSAGE);field.requestFocusInWindow();}
    private JPanel cardForm(String title){JPanel card=new JPanel();card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));card.setBackground(WHITE);card.setBorder(new CompoundBorder(new LineBorder(new Color(220,220,220),1,true),new EmptyBorder(14,16,14,16)));JLabel h=label(title);h.setFont(new Font("SansSerif",Font.BOLD,16));h.setBorder(new CompoundBorder(new MatteBorder(0,0,2,0,YELLOW),new EmptyBorder(0,0,8,0)));h.setAlignmentX(Component.LEFT_ALIGNMENT);card.add(h);card.add(Box.createVerticalStrut(10));return card;}
    private JPanel fieldRow(String caption,JComponent field){JPanel row=new JPanel(new BorderLayout(12,0));row.setBackground(WHITE);row.setMaximumSize(new Dimension(Integer.MAX_VALUE,42));JLabel l=label(caption);l.setPreferredSize(new Dimension(170,30));row.add(l,BorderLayout.WEST);row.add(field,BorderLayout.CENTER);row.setAlignmentX(Component.LEFT_ALIGNMENT);return row;}    private JPanel panel(){JPanel p=new JPanel(new GridLayout(0,2,12,12));p.setBackground(WHITE);p.setBorder(new EmptyBorder(18,18,18,18));return p;}
    private JTable table(String[] cols){DefaultTableModel m=new DefaultTableModel(cols,0){public boolean isCellEditable(int r,int c){return false;}};JTable t=new JTable(m);t.setRowHeight(27);t.setSelectionBackground(YELLOW);t.setSelectionForeground(BLACK);t.setGridColor(new Color(225,225,225));t.getTableHeader().setBackground(BLACK);t.getTableHeader().setForeground(WHITE);t.setFillsViewportHeight(true);return t;}
    private JLabel statusBadge(String value){boolean isOpen=value.equalsIgnoreCase("Open");JLabel badge=label("  "+value+"  ");badge.setOpaque(true);badge.setBackground(isOpen?new Color(210,242,215):new Color(255,224,224));badge.setForeground(isOpen?new Color(25,115,50):new Color(175,40,40));badge.setBorder(new EmptyBorder(3,6,3,6));return badge;}
    private DefaultTableModel tableModel(JTable t){return (DefaultTableModel)t.getModel();}private DefaultTableModel tModel(JTable t){return tableModel(t);}private JScrollPane scroll(JTable t){return new JScrollPane(t);}
    private JButton button(String s){JButton b=new JButton(s);b.setBackground(YELLOW);b.setForeground(BLACK);b.setFocusPainted(false);b.setFont(new Font("SansSerif",Font.BOLD,13));return b;}private JLabel label(String s){JLabel l=new JLabel(s);l.setForeground(BLACK);return l;}
    private String titleFrom(String s){int i=s.indexOf(' ',s.indexOf(')')>0?s.indexOf(')')+1:0);String marker=" seats=";int end=s.indexOf(marker);if(end<0)return s;int start=s.indexOf(' ',s.indexOf(')')>0?s.indexOf(')')+1:0);int codeEnd=s.indexOf(' ',start+1);return codeEnd>0?s.substring(codeEnd+1,end):s.substring(0,end);}
    private String yearFrom(String s){return s.startsWith("(")?s.substring(1,s.indexOf(')')):"";}private String seatText(String s){int i=s.indexOf(" seats=");return i<0?"":s.substring(i+7,s.indexOf(" open="));}private String moduleState(String code,String s){if(!s.endsWith("open=true"))return "Closed";String[] parts=seatText(s).split("/");if(parts.length==2)try{if(Integer.parseInt(parts[0])>=Integer.parseInt(parts[1]))return "Full";}catch(NumberFormatException ignored){}if(records.labDetails(code).stream().noneMatch(l->l.available()>0))return "Lab full";return "Open";}private String openText(String s){return s.endsWith("open=true")?"Open":"Closed";}
    private void show(JPanel p,int w,int h){frame.setContentPane(p);frame.setSize(w,h);frame.setResizable(false);frame.setLocationRelativeTo(null);frame.setVisible(true);}private void info(String title,String msg){JOptionPane.showMessageDialog(frame,msg,title,JOptionPane.INFORMATION_MESSAGE);}private void warn(String msg){JOptionPane.showMessageDialog(frame,msg,"Please check",JOptionPane.WARNING_MESSAGE);}private void error(String title,String msg){JOptionPane.showMessageDialog(frame,msg,title,JOptionPane.ERROR_MESSAGE);}
    public static void main(String[] args){SwingUtilities.invokeLater(()->{
        JComboBox<String> pc=new JComboBox<>(new String[]{"PC1 Monitor","PC2 ReentrantLock","PC3 BlockingQueue"});
        JComboBox<String> rw=new JComboBox<>(new String[]{"RW1 Semaphore","RW2 ReadWriteLock","RW3 CopyOnWriteArrayList"});
        JPanel config=new JPanel(new GridLayout(0,2,12,14));config.setBorder(new EmptyBorder(18,18,18,18));config.setBackground(WHITE);
        JLabel heading=new JLabel("Choose concurrency configuration");heading.setFont(new Font("SansSerif",Font.BOLD,16));
        config.add(heading);config.add(new JLabel(""));config.add(new JLabel("Producer-Consumer:"));config.add(pc);config.add(new JLabel("Readers-Writers:"));config.add(rw);
        int result=JOptionPane.showConfirmDialog(null,config,"Startup configuration",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(result!=JOptionPane.OK_OPTION)return;
        String p=(String)pc.getSelectedItem(),r=(String)rw.getSelectedItem();
        if(p==null||r==null){JOptionPane.showMessageDialog(null,"Choose both implementations before continuing.","Configuration required",JOptionPane.ERROR_MESSAGE);return;}
        new Main(p.substring(0,3),r.substring(0,3));
    });}
}
